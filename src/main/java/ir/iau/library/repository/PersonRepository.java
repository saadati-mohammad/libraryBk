package ir.iau.library.repository;

import ir.iau.library.entity.Person;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PersonRepository extends JpaRepository<Person, Long>, JpaSpecificationExecutor<Person> {
    boolean existsByEmail(String email);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByNationalId(String nationalId);
    List<Person> findByEmailInIgnoreCase(Collection<String> emails);
    List<Person> findByNationalIdIn(Collection<String> nationalIds);

    /** Load the member's assigned plan with the entity so DTO mapping is safe after the repository call. */
    @Override
    @EntityGraph(attributePaths = "membershipPlan")
    Optional<Person> findById(Long id);

    /** Serialize member-level loan/reservation caps across concurrent requests. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "membershipPlan")
    @Query("select p from Person p where p.id = :id")
    Optional<Person> findByIdForUpdate(@Param("id") Long id);

    /** Keep plan fields initialized for paged list DTOs without loading the lazy profile-picture blob. */
    @Override
    @EntityGraph(attributePaths = "membershipPlan")
    Page<Person> findAll(Specification<Person> spec, Pageable pageable);

    /** Members that are not deactivated. Used by the dashboard. */
    long countByActiveTrue();

    boolean existsByMembershipPlan_Id(Long membershipPlanId);
}
