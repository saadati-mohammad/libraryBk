package ir.iau.library.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

/**
 * Read-model for {@code Book}.
 *
 * <p>Mirrors every non-blob field of the entity so the existing JSON contract is
 * preserved field-for-field, but deliberately omits {@code bookCoverFile} (a
 * {@code LONGBLOB}). Previously the controller serialized the raw entity, so every
 * list/get response embedded the full cover image as base64.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookDto {
    private Long id;
    @NotBlank(message = "عنوان کتاب الزامی است")
    @Size(max = 255, message = "عنوان کتاب نمی‌تواند بیش از ۲۵۵ کاراکتر باشد")
    private String title;

    @NotBlank(message = "نام نویسنده الزامی است")
    @Size(max = 255, message = "نام نویسنده نمی‌تواند بیش از ۲۵۵ کاراکتر باشد")
    private String author;
    private String translator;
    private String publisher;
    private String isbn10;
    private String isbn13;
    private String description;
    private String deweyDecimal;
    private String congressClassification;
    @NotBlank(message = "موضوع الزامی است")
    private String subject;
    private String summary;
    private LocalDate publicationDate;
    @Min(value = 1, message = "تعداد صفحات باید حداقل ۱ باشد")
    private Integer pageCount;
    private String language;
    private String edition;
    @Min(value = 0, message = "تعداد نسخه‌ها نمی‌تواند منفی باشد")
    private Integer copyCount;
    private String librarySection;
    private String shelfCode;
    private String rowNumbers;
    private String columnNumber;
    private String positionNote;
    private Boolean active;
    /**
     * True when the book has a stored cover image. The bytes themselves are served by
     * {@code GET /api/book/{id}/cover} so a list response never embeds image payloads; the flag
     * lets the UI request the image only for the rows that actually have one.
     */
    private Boolean hasCover;

    /** Optional Work (intellectual work) link for Work/Edition/Item model. */
    private Long workId;
    private String workTitle;

    @JsonIgnore
    @AssertTrue(message = "شابک ۱۰ یا ۱۳ رقمی الزامی است")
    public boolean isIsbnIdentifierPresent() {
        return (isbn10 != null && !isbn10.isBlank()) || (isbn13 != null && !isbn13.isBlank());
    }
}
