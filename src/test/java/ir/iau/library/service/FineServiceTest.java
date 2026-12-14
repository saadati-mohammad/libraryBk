package ir.iau.library.service;

import ir.iau.library.dto.FineDto;
import ir.iau.library.entity.Fine;
import ir.iau.library.entity.FineStatus;
import ir.iau.library.entity.Person;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.FineRepository;
import ir.iau.library.repository.PaymentRepository;
import ir.iau.library.repository.PersonRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FineServiceTest {

    @Mock private FineRepository fines;
    @Mock private PaymentRepository payments;
    @Mock private PersonRepository people;
    @Mock private BookLoanRepository loans;

    @InjectMocks private FineService service;

    private Person person() {
        return Person.builder().id(1L).firstName("Ada").lastName("Lovelace").email("a@b.com").nationalId("1").active(true).build();
    }

    @Test
    void partialPayment_keepsFineOutstandingWithRemainingBalance() {
        Person p = person();
        Fine fine = Fine.builder().id(10L).person(p).amount(100000).paidAmount(0).currency("IRR")
                .reason("OVERDUE").status(FineStatus.OUTSTANDING).createdAt(Instant.now()).build();
        when(fines.findById(10L)).thenReturn(Optional.of(fine));
        when(fines.save(any(Fine.class))).thenAnswer(inv -> inv.getArgument(0));
        when(payments.save(any())).thenAnswer(inv -> inv.getArgument(0));

        FineDto dto = service.pay(10L, "admin", 30000, "CASH", null, "partial");

        ArgumentCaptor<Fine> captor = ArgumentCaptor.forClass(Fine.class);
        verify(fines).save(captor.capture());
        Fine saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(FineStatus.PARTIALLY_PAID);
        assertThat(saved.getPaidAmount()).isEqualTo(30000);
        assertThat(saved.getPaidAt()).isNull();
        assertThat(dto.outstandingAmount()).isEqualTo(70000);
        verify(payments).save(any());
    }

    @Test
    void fullPayment_marksFinePaid() {
        Person p = person();
        Fine fine = Fine.builder().id(10L).person(p).amount(50000).paidAmount(0).currency("IRR")
                .reason("OVERDUE").status(FineStatus.OUTSTANDING).createdAt(Instant.now()).build();
        when(fines.findById(10L)).thenReturn(Optional.of(fine));
        when(fines.save(any(Fine.class))).thenAnswer(inv -> inv.getArgument(0));
        when(payments.save(any())).thenAnswer(inv -> inv.getArgument(0));

        FineDto dto = service.pay(10L, "admin", null, "CASH", null, null);

        ArgumentCaptor<Fine> captor = ArgumentCaptor.forClass(Fine.class);
        verify(fines).save(captor.capture());
        Fine saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(FineStatus.PAID);
        assertThat(saved.getPaidAmount()).isEqualTo(50000);
        assertThat(saved.getPaidAt()).isNotNull();
        assertThat(dto.outstandingAmount()).isEqualTo(0);
    }

    @Test
    void overpayment_isRejected() {
        Person p = person();
        Fine fine = Fine.builder().id(10L).person(p).amount(50000).paidAmount(20000).currency("IRR")
                .reason("OVERDUE").status(FineStatus.PARTIALLY_PAID).createdAt(Instant.now()).build();
        when(fines.findById(10L)).thenReturn(Optional.of(fine));

        assertThatThrownBy(() -> service.pay(10L, "admin", 40000, "CASH", null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exceeds outstanding");
        verify(payments, never()).save(any());
        verify(fines, never()).save(any());
    }
}
