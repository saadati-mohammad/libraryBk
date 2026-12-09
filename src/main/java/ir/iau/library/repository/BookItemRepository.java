package ir.iau.library.repository;

import ir.iau.library.entity.BookItem;
import ir.iau.library.entity.BookItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookItemRepository extends JpaRepository<BookItem, Long> {
    List<BookItem> findByBookIdOrderByIdAsc(Long bookId);
    Optional<BookItem> findByBarcode(String barcode);
    boolean existsByBarcode(String barcode);
    long countByBookIdAndStatus(Long bookId, BookItemStatus status);
    List<BookItem> findByBook_WorkIdOrderByIdAsc(Long workId);
}
