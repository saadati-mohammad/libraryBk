package ir.iau.library.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "membership_plan")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class MembershipPlan {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 64)
    private String code;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(length = 1000)
    private String description;
    @Column(name = "loan_days", nullable = false)
    private Integer loanDays;
    @Column(name = "max_loans", nullable = false)
    private Integer maxLoans;
    @Column(name = "max_renewals", nullable = false)
    private Integer maxRenewals;
    @Column(name = "max_reservations", nullable = false)
    private Integer maxReservations;
    @Column(name = "fine_per_day", nullable = false)
    private Integer finePerDay;
    @Column(nullable = false)
    private Boolean active;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
