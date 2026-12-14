package ir.iau.library.repository;
import ir.iau.library.entity.SubjectEntity;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SubjectEntityRepository extends JpaRepository<SubjectEntity, Long> {
    java.util.List<SubjectEntity> findByNameContainingIgnoreCase(String name);
}
