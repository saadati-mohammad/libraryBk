package ir.iau.library.dto;

import ir.iau.library.entity.Reservation;
import java.time.LocalDate;

public record MemberReservationDto(Long id, Long bookId, String title, String author,
                                   Long workId, String workTitle,
                                   LocalDate reservationDate, LocalDate expiryDate, String status,
                                   Integer queuePosition, String pickupLocation,
                                   LocalDate pickupExpiryDate, LocalDate suspendedUntil) {
    public static MemberReservationDto from(Reservation reservation) {
        Long workId = null;
        String workTitle = null;
        try {
            if (reservation.getBook() != null && reservation.getBook().getWork() != null) {
                workId = reservation.getBook().getWork().getId();
                workTitle = reservation.getBook().getWork().getTitle();
            }
        } catch (Exception ignored) { /* defensive */ }
        return new MemberReservationDto(reservation.getId(), reservation.getBook().getId(),
                reservation.getBook().getTitle(), reservation.getBook().getAuthor(),
                workId, workTitle,
                reservation.getReservationDate(), reservation.getExpiryDate(), reservation.getStatus().name(),
                reservation.getQueuePosition(), reservation.getPickupLocation(),
                reservation.getPickupExpiryDate(), reservation.getSuspendedUntil());
    }
}
