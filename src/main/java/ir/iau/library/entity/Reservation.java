package ir.iau.library.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

import java.time.LocalDate;

@Entity
@Audited
@Table(name = "reservations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Reservation {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDate reservationDate;
    private LocalDate expiryDate;

    @Enumerated(EnumType.STRING)
    private ReservationStatus status; // ACTIVE, EXPIRED, FULFILLED

    @ManyToOne(optional = false)
    @JoinColumn(name = "person_id")
    private Person person;

    @ManyToOne(optional = false)
    @JoinColumn(name = "book_id")
    private Book book;

    @Column(name = "queue_position")
    private Integer queuePosition;

    @Column(name = "notified_at")
    private java.time.Instant notifiedAt;

    @Column(name = "pickup_location", length = 200)
    private String pickupLocation;

    @Column(name = "suspended_until")
    private java.time.LocalDate suspendedUntil;

    @Column(name = "pickup_code", length = 40)
    private String pickupCode;

    @Column(name = "pickup_expiry_date")
    private LocalDate pickupExpiryDate;

    @Column(length = 1000)
    private String notes;

    @NotAudited
    @Version
    private Long version;
}