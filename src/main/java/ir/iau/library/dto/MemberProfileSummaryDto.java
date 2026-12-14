
package ir.iau.library.dto;
import lombok.*;
import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class MemberProfileSummaryDto {
    private PersonDto person;
    private long activeLoans;
    private long overdueLoans;
    private long activeReservations;
    private long outstandingFineAmount;
    private boolean blocked;
    private List<BookLoanDto> recentLoans;
    private List<FineDto> outstandingFines;
}
