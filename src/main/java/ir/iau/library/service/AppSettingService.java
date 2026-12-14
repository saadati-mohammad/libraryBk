package ir.iau.library.service;

import ir.iau.library.entity.AppSetting;
import ir.iau.library.repository.AppSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AppSettingService {
    private final AppSettingRepository repository;

    @Transactional(readOnly = true)
    public List<AppSetting> list() { return repository.findAll(); }

    @Transactional(readOnly = true)
    public AppSetting get(String key) {
        return repository.findById(key).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Setting not found"));
    }

    @Transactional(readOnly = true)
    public String getValueOrDefault(String key, String defaultValue) {
        return repository.findById(key).map(AppSetting::getSettingValue).filter(v -> v != null && !v.isBlank()).orElse(defaultValue);
    }

    @Transactional(readOnly = true)
    public int getIntOrDefault(String key, int defaultValue) {
        try {
            return Integer.parseInt(getValueOrDefault(key, String.valueOf(defaultValue)));
        } catch (Exception e) {
            return defaultValue;
        }
    }

    @Transactional(readOnly = true)
    public boolean getBooleanOrDefault(String key, boolean defaultValue) {
        return Boolean.parseBoolean(getValueOrDefault(key, String.valueOf(defaultValue)));
    }

    @Transactional
    public AppSetting put(String key, String value, String description, String actor) {
        AppSetting setting = repository.findById(key).orElse(AppSetting.builder().settingKey(key).build());
        setting.setSettingValue(value);
        if (description != null) setting.setDescription(description);
        setting.setUpdatedAt(Instant.now());
        setting.setUpdatedBy(actor);
        return repository.save(setting);
    }
}
