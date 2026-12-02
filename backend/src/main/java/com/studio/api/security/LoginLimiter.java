package com.studio.api.security;

import com.studio.api.error.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.*;
import java.util.*;

@Component
public class LoginLimiter {
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private final Map<String, Bucket> buckets = new HashMap<>();

    public synchronized void attempt(String address, String login) {
        Instant now = Instant.now();
        buckets.values().removeIf(bucket -> !bucket.until.isAfter(now));
        if (buckets.size() >= 10_000) throw blocked();
        Bucket ip = buckets.computeIfAbsent("ip:" + address, key -> new Bucket(now.plus(WINDOW)));
        Bucket account = buckets.computeIfAbsent("account:" + login, key -> new Bucket(now.plus(WINDOW)));
        if (ip.count >= 40 || account.count >= 8) throw blocked();
        ip.count++;
        account.count++;
    }

    public synchronized void success(String login) { buckets.remove("account:" + login); }

    private static ApiError blocked() {
        return new ApiError(HttpStatus.TOO_MANY_REQUESTS, "Слишком много попыток входа. Повторите через несколько минут");
    }

    private static class Bucket {
        final Instant until;
        int count;
        Bucket(Instant until) { this.until = until; }
    }
}
