package ir.iau.library.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "holiday")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Holiday {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "holiday_date", nullable = false, unique = true)
    private LocalDate date;
    @Column(length = 200)
    private String name;
    @Column(name = "is_recurring")
    private Boolean recurring;
}
