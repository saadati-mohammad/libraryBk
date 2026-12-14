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
    void put_createsNewSetting() {
        when(repository.findById("loan.max")).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppSetting saved = service.put("loan.max", "5", "Max loans", "admin");

        assertThat(saved.getSettingKey()).isEqualTo("loan.max");
        assertThat(saved.getSettingValue()).isEqualTo("5");
        assertThat(saved.getUpdatedBy()).isEqualTo("admin");
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    void put_updatesExistingSetting() {
        AppSetting existing = AppSetting.builder().settingKey("loan.max").settingValue("5").updatedAt(Instant.now()).build();
        when(repository.findById("loan.max")).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AppSetting saved = service.put("loan.max", "7", "Changed", "admin");

        assertThat(saved.getSettingKey()).isEqualTo("loan.max");
        assertThat(saved.getSettingValue()).isEqualTo("7");
        assertThat(saved.getDescription()).isEqualTo("Changed");
    }

    @Test
    void getIntOrDefault_returnsDefaultWhenMissingOrInvalid() {
        when(repository.findById("missing")).thenReturn(Optional.empty());
        assertThat(service.getIntOrDefault("missing", 42)).isEqualTo(42);

        when(repository.findById("bad")).thenReturn(Optional.of(AppSetting.builder().settingKey("bad").settingValue("oops").build()));
        assertThat(service.getIntOrDefault("bad", 42)).isEqualTo(42);
    }

    @Test
    void getValueOrDefault_returnsValueOrDefault() {
        when(repository.findById("k")).thenReturn(Optional.of(AppSetting.builder().settingKey("k").settingValue("hello").build()));
        assertThat(service.getValueOrDefault("k", "def")).isEqualTo("hello");

        when(repository.findById("blank")).thenReturn(Optional.of(AppSetting.builder().settingKey("blank").settingValue("   ").build()));
        assertThat(service.getValueOrDefault("blank", "def")).isEqualTo("def");
    }
}
