package ir.iau.library.dto;

import lombok.*;

import java.time.Instant;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class WorkDto {
    private Long id;
    private String title;
    private String normalizedTitle;
    private String description;
    private String subject;
    private Instant createdAt;
    private Instant updatedAt;
    /** Number of linked editions (Book records). */
    private Long editionCount;
}
