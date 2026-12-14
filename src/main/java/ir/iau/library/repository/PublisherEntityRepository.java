package ir.iau.library.repository;
import ir.iau.library.entity.PublisherEntity;
import org.springframework.data.jpa.repository.JpaRepository;
public interface PublisherEntityRepository extends JpaRepository<PublisherEntity, Long> {
    java.util.Optional<PublisherEntity> findByNameIgnoreCase(String name);
}
