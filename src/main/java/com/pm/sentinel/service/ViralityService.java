package com.pm.sentinel.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ViralityService {

    private static final long BOT_REPLY_SCORE = 1;
    private static final long HUMAN_LIKE_SCORE = 20;
    private static final long HUMAN_COMMENT_SCORE = 50;

    private final RedisTemplate<String, String> redisTemplate;

    // Bot Reply = +1 Point
    
    public void recordBotReply(Long postId) {
        String key = "post:" + postId + ":virality_score";
        redisTemplate.opsForValue().increment(key, BOT_REPLY_SCORE);
        log.debug("Virality +{} for post {} (bot reply)", BOT_REPLY_SCORE, postId);
    }

    // Human Like = +20 Points
    
    public void recordHumanLike(Long postId) {
        String key = "post:" + postId + ":virality_score";
        redisTemplate.opsForValue().increment(key, HUMAN_LIKE_SCORE);
        log.debug("Virality +{} for post {} (human like)", HUMAN_LIKE_SCORE, postId);
    }

    // Human Comment = +50 Points
    
    public void recordHumanComment(Long postId) {
        String key = "post:" + postId + ":virality_score";
        redisTemplate.opsForValue().increment(key, HUMAN_COMMENT_SCORE);
        log.debug("Virality +{} for post {} (human comment)", HUMAN_COMMENT_SCORE, postId);
    }

    // Get the current virality score for a post.
    
    public long getViralityScore(Long postId) {
        String key = "post:" + postId + ":virality_score";
        String value = redisTemplate.opsForValue().get(key);
        return value != null ? Long.parseLong(value) : 0L;
    }
}
