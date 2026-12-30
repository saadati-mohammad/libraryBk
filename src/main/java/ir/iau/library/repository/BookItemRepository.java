package ir.iau.library.repository;

import ir.iau.library.entity.BookItem;
import ir.iau.library.entity.BookItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookItemRepository extends JpaRepository<BookItem, Long> {
    List<BookItem> findByBookIdOrderByIdAsc(Long bookId);

    @Query("""
            select item from BookItem item
            where item.active = true
              and (:locationCode is null or item.locationCode = :locationCode)
            order by item.id asc
            """)
    List<BookItem> findActiveForInventorySnapshot(@Param("locationCode") String locationCode);
    Optional<BookItem> findByBarcode(String barcode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from BookItem item where item.id in :ids")
    List<BookItem> findAllByIdForUpdate(@Param("ids") java.util.Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from BookItem item where item.id = :id")
    Optional<BookItem> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from BookItem item where item.barcode = :barcode")
    Optional<BookItem> findByBarcodeForUpdate(@Param("barcode") String barcode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<BookItem> findByBookIdAndActiveTrueAndStatusOrderByIdAsc(Long bookId, BookItemStatus status);
    boolean existsByBarcode(String barcode);
    long countByBookIdAndStatus(Long bookId, BookItemStatus status);

    @Query("SELECT bi FROM BookItem bi WHERE bi.book.work.id = :workId ORDER BY bi.id ASC")
    List<BookItem> findByBook_Work_IdOrderByIdAsc(@Param("workId") Long workId);
}
