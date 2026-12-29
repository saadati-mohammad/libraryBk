package ir.iau.library.repository;

import ir.iau.library.entity.MembershipPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MembershipPlanRepository extends JpaRepository<MembershipPlan, Long> {
    Optional<MembershipPlan> findByCodeIgnoreCase(String code);
    java.util.List<MembershipPlan> findByActiveTrueOrderByNameAsc();
    boolean existsByCodeIgnoreCase(String code);
}
