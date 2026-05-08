package com.pm.sentinel.service;

import com.pm.sentinel.exception.CooldownActiveException;
import com.pm.sentinel.exception.TooManyRequestsException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

// All Redis atomic lock logic lives here.

// Thread Safety Approach:
// - Horizontal Cap uses a Lua script executed atomically on Redis.
//   Redis is single-threaded — a Lua script is one indivisible command.
// - Cooldown Cap uses SET NX EX, which is also atomic.
// - Vertical Cap is a pure in-memory check (no shared state).

@Slf4j
@Service
@RequiredArgsConstructor
public class GuardrailService {

    private static final int HORIZONTAL_CAP_LIMIT = 100;
    private static final int VERTICAL_CAP_LIMIT = 20;
    private static final Duration COOLDOWN_DURATION = Duration.ofMinutes(10);

    private final RedisTemplate<String, String> redisTemplate;
    private final RedisScript<Long> horizontalCapScript;

    /**
     * Horizontal Cap — Atomic Lua script.
     *
     * Atomically increments the bot count for a post.
     * If the count exceeds the limit, it decrements back and returns 0 (rejected).
     * This runs as a single command on Redis — no interleaving possible.
     *
     * @param postId the post ID to check
     * @throws TooManyRequestsException if the bot reply limit is reached
     */
    public void checkAndIncrementBotCount(Long postId) {
        String key = "post:" + postId + ":bot_count";
        Long result = redisTemplate.execute(
                horizontalCapScript,
                List.of(key),
                String.valueOf(HORIZONTAL_CAP_LIMIT)
        );

        if (result != null && result == 0L) {
            throw new TooManyRequestsException(
                    "Bot reply limit of " + HORIZONTAL_CAP_LIMIT + " reached for post " + postId);
        }
    }

    /**
     * Cooldown Cap — SET NX EX (atomic).
     *
     * Only one thread can "win" the key creation. If the key already exists,
     * the bot is on cooldown for that human.
     *
     * @param botId   the bot attempting to interact
     * @param humanId the human being interacted with
     * @throws CooldownActiveException if the bot is on cooldown for this human
     */
    public void checkCooldown(Long botId, Long humanId) {
        String key = "cooldown:bot_" + botId + ":human_" + humanId;
        Boolean isNew = redisTemplate.opsForValue()
                .setIfAbsent(key, "1", COOLDOWN_DURATION);

        if (Boolean.FALSE.equals(isNew)) {
            throw new CooldownActiveException(
                    "Bot " + botId + " is on cooldown for user " + humanId + ". Try again in 10 minutes.");
        }
    }

    /**
     * Vertical Cap — simple depth check.
     *
     * @param depthLevel the depth level of the comment
     * @throws TooManyRequestsException if depth exceeds the limit
     */
    public void checkDepthLevel(int depthLevel) {
        if (depthLevel > VERTICAL_CAP_LIMIT) {
            throw new TooManyRequestsException(
                    "Maximum comment depth of " + VERTICAL_CAP_LIMIT + " exceeded (requested: " + depthLevel + ")");
        }
    }

    /**
     * Compensation: decrement bot count if DB write fails after Redis increment succeeded.
     */
    public void rollbackBotCount(Long postId) {
        String key = "post:" + postId + ":bot_count";
        redisTemplate.opsForValue().decrement(key);
        log.warn("Rolled back bot count for post {}", postId);
    }

    /**
     * Compensation: delete cooldown key if DB write fails after cooldown was set.
     */
    public void rollbackCooldown(Long botId, Long humanId) {
        String key = "cooldown:bot_" + botId + ":human_" + humanId;
        redisTemplate.delete(key);
        log.warn("Rolled back cooldown for bot {} / human {}", botId, humanId);
    }
}
