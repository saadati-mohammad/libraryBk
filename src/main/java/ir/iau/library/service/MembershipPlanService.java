package ir.iau.library.service;

import ir.iau.library.entity.MembershipPlan;
import ir.iau.library.repository.MembershipPlanRepository;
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
        return repository.save(plan);
    }

    @Transactional
    public MembershipPlan update(Long id, MembershipPlan patch) {
        MembershipPlan plan = get(id);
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
        return repository.save(plan);
    }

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
