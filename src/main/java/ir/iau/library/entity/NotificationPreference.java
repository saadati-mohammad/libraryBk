package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="notification_preference")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NotificationPreference {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name="person_id", nullable=false)
    private Long personId;
    @Builder.Default @Column(name="email_enabled", nullable=false) private Boolean emailEnabled = true;
    @Builder.Default @Column(name="sms_enabled", nullable=false) private Boolean smsEnabled = false;
    @Builder.Default @Column(name="push_enabled", nullable=false) private Boolean pushEnabled = false;
    @Column(name="quiet_hours_start", length=10) private String quietHoursStart;
    @Column(name="quiet_hours_end", length=10) private String quietHoursEnd;
}
