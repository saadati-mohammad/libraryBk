package ir.iau.library.service;

import ir.iau.library.entity.MembershipPlan;
import ir.iau.library.repository.MembershipPlanRepository;
import ir.iau.library.repository.PersonRepository;
import ir.iau.library.entity.Person;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MembershipPlanService {
    private final MembershipPlanRepository repository;
    private final PersonRepository people;
    private final AuditEventService auditEventService;

    @Transactional(readOnly = true)
    public List<MembershipPlan> list() { return repository.findAll(); }

    @Transactional(readOnly = true)
    public List<MembershipPlan> listActive() { return repository.findByActiveTrueOrderByNameAsc(); }

    @Transactional(readOnly = true)
    public MembershipPlan get(Long id) {
        return repository.findById(id).orElseThrow(() -> new EntityNotFoundException("Membership plan not found"));
    }

    @Transactional
    public MembershipPlan create(MembershipPlan plan) {
        return create(plan, "system");
    }

    @Transactional
    public MembershipPlan create(MembershipPlan plan, String actor) {
        if (plan.getCode() == null || plan.getCode().isBlank()) throw new IllegalArgumentException("code is required");
        if (repository.existsByCodeIgnoreCase(plan.getCode().trim())) throw new IllegalStateException("Plan code already exists");
        plan.setId(null);
        plan.setCode(plan.getCode().trim().toUpperCase());
        if (plan.getActive() == null) plan.setActive(true);
        if (plan.getLoanDays() == null) plan.setLoanDays(14);
        if (plan.getMaxLoans() == null) plan.setMaxLoans(5);
        if (plan.getMaxRenewals() == null) plan.setMaxRenewals(2);
        if (plan.getMaxReservations() == null) plan.setMaxReservations(3);
        if (plan.getFinePerDay() == null) plan.setFinePerDay(0);
        plan.setCreatedAt(Instant.now());
        validate(plan);
        plan.setUpdatedAt(plan.getCreatedAt());
        MembershipPlan saved = repository.save(plan);
        auditEventService.record(actor, "MEMBERSHIP_PLAN_CREATED", "MembershipPlan",
                String.valueOf(saved.getId()), planAudit(saved));
        return saved;
    }

    @Transactional
    public MembershipPlan update(Long id, MembershipPlan patch) {
        return update(id, patch, "system");
    }

    @Transactional
    public MembershipPlan update(Long id, MembershipPlan patch, String actor) {
        MembershipPlan plan = get(id);
        Map<String, Object> before = planAudit(plan);
        if (patch.getName() != null && !patch.getName().isBlank()) plan.setName(patch.getName().trim());
        if (patch.getDescription() != null) plan.setDescription(patch.getDescription());
        if (patch.getLoanDays() != null) plan.setLoanDays(patch.getLoanDays());
        if (patch.getMaxLoans() != null) plan.setMaxLoans(patch.getMaxLoans());
        if (patch.getMaxRenewals() != null) plan.setMaxRenewals(patch.getMaxRenewals());
        if (patch.getMaxReservations() != null) plan.setMaxReservations(patch.getMaxReservations());
        if (patch.getFinePerDay() != null) plan.setFinePerDay(patch.getFinePerDay());
        if (patch.getActive() != null) plan.setActive(patch.getActive());
        validate(plan);
        plan.setUpdatedAt(Instant.now());
        MembershipPlan saved = repository.save(plan);
        Map<String, Object> detail = new HashMap<>();
        detail.put("before", before);
        detail.put("after", planAudit(saved));
        auditEventService.record(actor, "MEMBERSHIP_PLAN_UPDATED", "MembershipPlan",
                String.valueOf(id), detail);
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        delete(id, "system");
    }

    @Transactional
    public void delete(Long id, String actor) {
        MembershipPlan plan = repository.findById(id).orElse(null);
        if (plan == null) return;
        if (people.existsByMembershipPlan_Id(id)) {
            throw new IllegalStateException("This plan is assigned to members; reassign them before deleting it");
        }
        auditEventService.record(actor, "MEMBERSHIP_PLAN_DELETED", "MembershipPlan",
                String.valueOf(id), planAudit(plan));
        repository.delete(plan);
    }

    private static Map<String, Object> planAudit(MembershipPlan plan) {
        Map<String, Object> values = new HashMap<>();
        values.put("code", plan.getCode());
        values.put("name", plan.getName());
        values.put("loanDays", plan.getLoanDays());
        values.put("maxLoans", plan.getMaxLoans());
        values.put("maxRenewals", plan.getMaxRenewals());
        values.put("maxReservations", plan.getMaxReservations());
        values.put("finePerDay", plan.getFinePerDay());
        values.put("active", plan.getActive());
        return values;
    }

    @Transactional
    public AssignmentResult assignMembers(Long planId, List<Long> personIds, String actor) {
        if (personIds == null || personIds.isEmpty() || personIds.size() > 500) {
            throw new IllegalArgumentException("Select between 1 and 500 members");
        }
        var uniqueIds = new java.util.LinkedHashSet<>(personIds);
        if (uniqueIds.size() != personIds.size() || uniqueIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new IllegalArgumentException("Member ids must be positive and unique");
        }

        MembershipPlan plan = planId == null ? null : get(planId);
        if (plan != null && !Boolean.TRUE.equals(plan.getActive())) {
            throw new IllegalArgumentException("An inactive membership plan cannot be newly assigned");
        }

        var orderedIds = uniqueIds.stream().sorted().toList();
        int updated = 0;
        List<Long> changedMemberIds = new ArrayList<>();
        for (Long personId : orderedIds) {
            Person person = people.findByIdForUpdate(personId)
                    .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Member not found: " + personId));
            Long currentPlanId = person.getMembershipPlan() == null ? null : person.getMembershipPlan().getId();
            Long requestedPlanId = plan == null ? null : plan.getId();
            if (!java.util.Objects.equals(currentPlanId, requestedPlanId)) {
                person.setMembershipPlan(plan);
                people.save(person);
                updated++;
                changedMemberIds.add(personId);
            }
        }

        Map<String, Object> detail = new HashMap<>();
        detail.put("planId", planId);
        detail.put("requestedCount", personIds.size());
        detail.put("updatedCount", updated);
        detail.put("personIds", changedMemberIds);
        auditEventService.record(actor, "MEMBERSHIP_PLAN_BULK_ASSIGNED", "MembershipPlan",
                String.valueOf(planId), detail);
        return new AssignmentResult(planId, personIds.size(), updated);
    }

    public record AssignmentResult(Long planId, int requestedCount, int updatedCount) {}

    private void validate(MembershipPlan plan) {
        if (plan.getCode() == null || !plan.getCode().matches("[A-Z0-9][A-Z0-9._-]{0,63}")) {
            throw new IllegalArgumentException("Plan code must be 1-64 characters and contain only A-Z, 0-9, dot, underscore or hyphen");
        }
        if (plan.getName() == null || plan.getName().isBlank() || plan.getName().length() > 120) {
            throw new IllegalArgumentException("Plan name is required and must be at most 120 characters");
        }
        if (plan.getDescription() != null && plan.getDescription().length() > 1000) {
            throw new IllegalArgumentException("Plan description must be at most 1000 characters");
        }
        if (plan.getLoanDays() == null || plan.getLoanDays() < 1
                || plan.getMaxLoans() == null || plan.getMaxLoans() < 1
                || plan.getMaxRenewals() == null || plan.getMaxRenewals() < 0
                || plan.getMaxReservations() == null || plan.getMaxReservations() < 0
                || plan.getFinePerDay() == null || plan.getFinePerDay() < 0) {
            throw new IllegalArgumentException("Plan limits must be valid; loanDays and maxLoans must be positive, other values non-negative");
        }
    }
}
