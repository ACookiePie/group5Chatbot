package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.platform.PlatformConfigService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TokenEpochService {

    private static final long CACHE_MILLIS = 3000L;

    private final PlatformConfigService platformConfigService;
    private volatile String cached;
    private volatile long cachedAt;

    public String currentEpoch() {
        long now = System.currentTimeMillis();
        if (cached != null && now - cachedAt < CACHE_MILLIS) {
            return cached;
        }
        String value = platformConfigService.get("token_epoch");
        cached = value == null ? "" : value;
        cachedAt = now;
        return cached;
    }

    public String rotate() {
        String uuid = UUID.randomUUID().toString();
        platformConfigService.set("token_epoch", uuid, null);
        cached = uuid;
        cachedAt = System.currentTimeMillis();
        return uuid;
    }

    public String ensureInitialized() {
        String value = currentEpoch();
        if (!value.isBlank()) {
            return value;
        }
        synchronized (this) {
            value = platformConfigService.get("token_epoch");
            if (value != null && !value.isBlank()) {
                cached = value;
                cachedAt = System.currentTimeMillis();
                return value;
            }
            return rotate();
        }
    }

    public void invalidateCache() {
        cached = null;
        cachedAt = 0L;
    }
}
