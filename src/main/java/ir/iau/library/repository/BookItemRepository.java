package ir.iau.library.repository;

import ir.iau.library.entity.BookItem;
import ir.iau.library.entity.BookItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookItemRepository extends JpaRepository<BookItem, Long> {
    List<BookItem> findByBookIdOrderByIdAsc(Long bookId);
    Optional<BookItem> findByBarcode(String barcode);
    boolean existsByBarcode(String barcode);
    long countByBookIdAndStatus(Long bookId, BookItemStatus status);

    @Query("SELECT bi FROM BookItem bi WHERE bi.book.work.id = :workId ORDER BY bi.id ASC")
    List<BookItem> findByBook_Work_IdOrderByIdAsc(@Param("workId") Long workId);
}
