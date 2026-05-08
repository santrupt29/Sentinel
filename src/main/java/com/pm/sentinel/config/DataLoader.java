package com.pm.sentinel.config;

import com.pm.sentinel.entity.Bot;
import com.pm.sentinel.entity.User;
import com.pm.sentinel.repository.BotRepository;
import com.pm.sentinel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataLoader implements CommandLineRunner {

    private final UserRepository userRepository;
    private final BotRepository botRepository;

    @Override
    public void run(String... args) {
        if (userRepository.count() == 0) {
            log.info("Seeding initial data...");

            // Seed users
            userRepository.save(User.builder().username("alice").isPremium(false).build());
            userRepository.save(User.builder().username("bob").isPremium(true).build());
            userRepository.save(User.builder().username("charlie").isPremium(false).build());

            // Seed bots
            for (int i = 1; i <= 200; i++) {
                botRepository.save(Bot.builder()
                        .name("Bot" + i)
                        .personaDescription("AI assistant bot #" + i)
                        .build());
            }

            log.info("Seeded 3 users and 200 bots.");
        } else {
            log.info("Data already exists, skipping seed.");
        }
    }
}
