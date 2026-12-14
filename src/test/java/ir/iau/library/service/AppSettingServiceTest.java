package ir.iau.library.service;

import ir.iau.library.entity.AppSetting;
import ir.iau.library.repository.AppSettingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppSettingServiceTest {

    @Mock private AppSettingRepository repository;
    @InjectMocks private AppSettingService service;

    @Test
    void upsert_createsNewSetting() {
        when(repository.findBySettingKey("loan.max")).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppSetting saved = service.upsert("loan.max", "5", "Max loans", "admin");

        assertThat(saved.getSettingKey()).isEqualTo("loan.max");
        assertThat(saved.getSettingValue()).isEqualTo("5");
        assertThat(saved.getUpdatedBy()).isEqualTo("admin");
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    void upsert_updatesExistingSetting() {
        AppSetting existing = AppSetting.builder().id(1L).settingKey("loan.max").settingValue("5").updatedAt(Instant.now()).build();
        when(repository.findBySettingKey("loan.max")).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppSetting saved = service.upsert("loan.max", "7", "Changed", "admin");

        assertThat(saved.getId()).isEqualTo(1L);
        assertThat(saved.getSettingValue()).isEqualTo("7");
        assertThat(saved.getDescription()).isEqualTo("Changed");
    }

    @Test
    void getInt_returnsDefaultWhenMissingOrInvalid() {
        when(repository.findBySettingKey("missing")).thenReturn(Optional.empty());
        assertThat(service.getInt("missing", 42)).isEqualTo(42);

        when(repository.findBySettingKey("bad")).thenReturn(Optional.of(AppSetting.builder().settingKey("bad").settingValue("oops").build()));
        assertThat(service.getInt("bad", 42)).isEqualTo(42);
    }

    @Test
    void getString_returnsTrimmedValueOrDefault() {
        when(repository.findBySettingKey("k")).thenReturn(Optional.of(AppSetting.builder().settingKey("k").settingValue("  hello  ").build()));
        assertThat(service.getString("k", "def")).isEqualTo("hello");
        when(repository.findBySettingKey("blank")).thenReturn(Optional.of(AppSetting.builder().settingKey("blank").settingValue("   ").build()));
        assertThat(service.getString("blank", "def")).isEqualTo("def");
    }
}
