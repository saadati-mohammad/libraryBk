
package ir.iau.library.service;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FeatureFlagService {
    private final AppSettingService appSettingService;
    public boolean isEnabled(String flag) {
        return Boolean.parseBoolean(appSettingService.getValueOrDefault("feature." + flag, "false"));
    }
}
