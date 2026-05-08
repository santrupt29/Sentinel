package com.pm.sentinel.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;


// CRON sweeper that runs every 5 minutes.
// Scans for all users with pending notifications in Redis,
// pops all pending messages, summarizes, and logs.

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationSweeper {

    private final RedisTemplate<String, String> redisTemplate;

    @Scheduled(fixedRate = 300_000) // every 5 minutes
    public void sweep() {
        Set<String> userIds = redisTemplate.opsForSet().members("active_notif_users");

        if (userIds == null || userIds.isEmpty()) {
            log.debug("Notification sweeper: no pending notifications.");
            return;
        }

        log.info("Notification sweeper: processing {} users with pending notifications.", userIds.size());

        for (String userId : userIds) {
            String pendingKey = "user:" + userId + ":pending_notifs";
            List<String> notifications = redisTemplate.opsForList().range(pendingKey, 0, -1);

            if (notifications != null && !notifications.isEmpty()) {
                String first = notifications.get(0);
                int othersCount = notifications.size() - 1;

                if (othersCount > 0) {
                    log.info("Summarized Push Notification for User {}: {} and {} others interacted with your posts.",
                            userId, first, othersCount);
                } else {
                    log.info("Summarized Push Notification for User {}: {}", userId, first);
                }

                // Clear the pending list
                redisTemplate.delete(pendingKey);
                // Remove from active users set
                redisTemplate.opsForSet().remove("active_notif_users", userId);
            }
        }
    }
}
