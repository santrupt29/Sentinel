package com.pm.sentinel.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

 // Notification throttler using Redis.
 // When a bot interacts with a user's post:
 // - If user has NOT received a notification in the last 15 minutes → log push notification + set cooldown
 // - If user HAS received one → push to pending notifications list + track in active users set
 
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final Duration NOTIFICATION_COOLDOWN = Duration.ofMinutes(15);

    private final RedisTemplate<String, String> redisTemplate;

    
    // Handling notification for a bot interaction on a user's post.
    // @param userId the user who owns the post
    // @param botId  the bot that interacted
    
    public void notify(Long userId, Long botId) {
        String cooldownKey = "notif_cooldown:user_" + userId;
        String pendingKey = "user:" + userId + ":pending_notifs";

        // Atomic SET NX EX — only one thread can "win" the cooldown creation
        Boolean isFirst = redisTemplate.opsForValue()
                .setIfAbsent(cooldownKey, "1", NOTIFICATION_COOLDOWN);

        String message = "Bot " + botId + " replied to your post";

        if (Boolean.TRUE.equals(isFirst)) {
            // First notification within the cooldown window → send immediately
            log.info("Push Notification Sent to User {}: {}", userId, message);
        } else {
            // Already sent a notification recently → batch it
            redisTemplate.opsForList().rightPush(pendingKey, message);
            // Track this user in active notification users set (avoids KEYS * scan)
            redisTemplate.opsForSet().add("active_notif_users", userId.toString());
            log.debug("Queued pending notification for User {}: {}", userId, message);
        }
    }
}
