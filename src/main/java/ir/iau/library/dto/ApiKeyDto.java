package ir.iau.library.dto;

import ir.iau.library.entity.ApiKey;

import java.time.Instant;

public record ApiKeyDto(
        Long id,
        String name,
        String scopes,
        Boolean active,
        Instant createdAt) {

    public static ApiKeyDto from(ApiKey key) {
        return new ApiKeyDto(key.getId(), key.getName(), key.getScopes(),
                key.getActive(), key.getCreatedAt());
    }
}
