package ir.iau.library.service;

import ir.iau.library.entity.MembershipPlan;
import ir.iau.library.repository.MembershipPlanRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MembershipPlanServiceTest {

    @Mock private MembershipPlanRepository repository;
    @InjectMocks private MembershipPlanService service;

    @Test
    void create_normalizesCodeAndDefaults() {
        MembershipPlan plan = MembershipPlan.builder().code(" gold ").name("Gold").build();
        when(repository.existsByCodeIgnoreCase("gold")).thenReturn(false);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MembershipPlan saved = service.create(plan);

        assertThat(saved.getCode()).isEqualTo("GOLD");
        assertThat(saved.getActive()).isTrue();
        assertThat(saved.getLoanDays()).isEqualTo(14);
        assertThat(saved.getMaxLoans()).isEqualTo(5);
        assertThat(saved.getMaxRenewals()).isEqualTo(2);
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void create_rejectsDuplicateCode() {
        MembershipPlan plan = MembershipPlan.builder().code("STD").name("Standard").build();
        when(repository.existsByCodeIgnoreCase("STD")).thenReturn(true);
        assertThatThrownBy(() -> service.create(plan)).isInstanceOf(IllegalStateException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void update_appliesPatch() {
        MembershipPlan existing = MembershipPlan.builder().id(1L).code("STD").name("Standard")
                .loanDays(14).maxLoans(5).maxRenewals(2).maxReservations(3).finePerDay(0).active(true).build();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        MembershipPlan patch = MembershipPlan.builder().name("Standard Plus").maxLoans(7).build();
        MembershipPlan saved = service.update(1L, patch);

        assertThat(saved.getName()).isEqualTo("Standard Plus");
        assertThat(saved.getMaxLoans()).isEqualTo(7);
        assertThat(saved.getCode()).isEqualTo("STD");
    }

    @Test
    void get_missingThrows() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(99L)).isInstanceOf(EntityNotFoundException.class);
    }
}
