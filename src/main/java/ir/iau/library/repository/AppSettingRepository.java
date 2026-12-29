package ir.iau.library.repository;

import ir.iau.library.entity.AppSetting;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AppSettingRepository extends JpaRepository<AppSetting, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select setting from AppSetting setting where setting.settingKey = :key")
    Optional<AppSetting> findBySettingKeyForUpdate(@Param("key") String key);
}
