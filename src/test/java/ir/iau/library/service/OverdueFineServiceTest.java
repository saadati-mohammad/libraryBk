package ir.iau.library.service;

import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.Fine;
import ir.iau.library.entity.FineStatus;
import ir.iau.library.entity.LoanStatus;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.FineRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OverdueFineServiceTest {

    @Mock private BookLoanRepository loans;
    @Mock private FineRepository fines;
    @Mock private AppSettingService settings;
    @Mock private FineLedgerService ledger;

    @InjectMocks private OverdueFineService service;

    private BookLoan overdueLoan(int daysOverdue) {
        BookLoan loan = mock(BookLoan.class);
        when(loan.getId()).thenReturn(42L);
        when(loan.getStatus()).thenReturn(LoanStatus.OVERDUE);
        when(loan.getDueDate()).thenReturn(LocalDate.now().minusDays(daysOverdue));
        when(loan.getPerson()).thenReturn(null);
        when(loan.getBook()).thenReturn(null);
        when(loans.findByStatus(LoanStatus.OVERDUE)).thenReturn(List.of(loan));
        when(loans.findByIdForUpdate(42L)).thenReturn(Optional.of(loan));
        return loan;
    }

    private void useDefaultSettings() {
        when(settings.getValueOrDefault(anyString(), anyString()))
                .thenAnswer(invocation -> invocation.getArgument(1));
    }

    @Test
    void createsIncrementalFineAfterPreviousFineWasFullyPaid() {
        overdueLoan(3);
        useDefaultSettings();
        Fine paid = Fine.builder()
                .id(10L).amount(10_000).paidAmount(10_000)
                .currency("IRR").reason("Previous overdue period")
                .status(FineStatus.PAID).build();
        when(fines.findByLoanIdOrderByCreatedAtDesc(42L)).thenReturn(List.of(paid));
        when(fines.save(any(Fine.class))).thenAnswer(invocation -> invocation.getArgument(0));

        int affected = service.accrueOverdueFines();

        ArgumentCaptor<Fine> saved = ArgumentCaptor.forClass(Fine.class);
        verify(fines).save(saved.capture());
        assertThat(affected).isEqualTo(1);
        assertThat(saved.getValue().getAmount()).isEqualTo(20_000);
        assertThat(saved.getValue().getPaidAmount()).isZero();
        assertThat(saved.getValue().getStatus()).isEqualTo(FineStatus.OUTSTANDING);
        verify(ledger).append(saved.getValue(), "CHARGE", 20_000, 20_000,
                "Automatic overdue accrual", "SYSTEM", null);
    }

    @Test
    void growsOnlyTheIncrementOnAnExistingPartiallyPaidFine() {
        overdueLoan(3);
        useDefaultSettings();
        Fine active = Fine.builder()
                .id(11L).amount(10_000).paidAmount(4_000)
                .currency("IRR").reason("Current overdue period")
                .status(FineStatus.PARTIALLY_PAID).build();
        when(fines.findByLoanIdOrderByCreatedAtDesc(42L)).thenReturn(List.of(active));
        when(fines.save(any(Fine.class))).thenAnswer(invocation -> invocation.getArgument(0));

        int affected = service.accrueOverdueFines();

        assertThat(affected).isEqualTo(1);
        assertThat(active.getAmount()).isEqualTo(30_000);
        assertThat(active.getPaidAmount()).isEqualTo(4_000);
        assertThat(active.getStatus()).isEqualTo(FineStatus.PARTIALLY_PAID);
        verify(ledger).append(active, "CHARGE", 20_000, 26_000,
                "Additional automatic overdue accrual", "SYSTEM", null);
    }

    @Test
    void continuesAccrualAfterAnEarlierFineWasWaived() {
        overdueLoan(3);
        useDefaultSettings();
        Fine waived = Fine.builder()
                .id(12L).amount(10_000).paidAmount(0)
                .currency("IRR").reason("Waived earlier period")
                .status(FineStatus.WAIVED).build();
        when(fines.findByLoanIdOrderByCreatedAtDesc(42L)).thenReturn(List.of(waived));
        when(fines.save(any(Fine.class))).thenAnswer(invocation -> invocation.getArgument(0));

        int affected = service.accrueOverdueFines();

        ArgumentCaptor<Fine> saved = ArgumentCaptor.forClass(Fine.class);
        verify(fines).save(saved.capture());
        assertThat(affected).isEqualTo(1);
        assertThat(saved.getValue().getAmount()).isEqualTo(20_000);
        assertThat(saved.getValue().getStatus()).isEqualTo(FineStatus.OUTSTANDING);
        verify(ledger).append(saved.getValue(), "CHARGE", 20_000, 20_000,
                "Automatic overdue accrual", "SYSTEM", null);
    }

    @Test
    void doesNotChangeHistoricalAmountsWhenTheFineIsAlreadyAtOrAboveTheCurrentCap() {
        overdueLoan(3);
        useDefaultSettings();
        Fine paid = Fine.builder()
                .id(13L).amount(40_000).paidAmount(40_000)
                .currency("IRR").reason("Previously paid")
                .status(FineStatus.PAID).build();
        when(fines.findByLoanIdOrderByCreatedAtDesc(42L)).thenReturn(List.of(paid));

        int affected = service.accrueOverdueFines();

        assertThat(affected).isZero();
        verify(fines, never()).save(any(Fine.class));
        verify(ledger, never()).append(any(), anyString(), anyInt(), any(), anyString(), anyString(), any());
    }
}
