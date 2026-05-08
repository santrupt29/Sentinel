package com.pm.sentinel.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.data.redis.serializer.StringRedisSerializer;

@Configuration
public class RedisConfig {

    @Bean
    public RedisTemplate<String, String> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(new StringRedisSerializer());
        template.afterPropertiesSet();
        return template;
    }

    
     // Lua script for the Horizontal Cap — atomic INCR + check + DECR.
     
     // Runs as a single atomic command on Redis. No other command can interleave.
     // INCR the bot count key
     // If count exceeds the limit, DECR it back and return 0 (rejected)
     // Otherwise return 1 (allowed)
     
    @Bean
    public RedisScript<Long> horizontalCapScript() {
        String script = """
                local count = redis.call('INCR', KEYS[1])
                if count > tonumber(ARGV[1]) then
                    redis.call('DECR', KEYS[1])
                    return 0
                end
                return 1
                """;
        return RedisScript.of(script, Long.class);
    }
}
