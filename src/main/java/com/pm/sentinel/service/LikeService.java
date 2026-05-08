package com.pm.sentinel.service;

import com.pm.sentinel.dto.request.LikePostRequest;
import com.pm.sentinel.entity.Like;
import com.pm.sentinel.entity.Post;
import com.pm.sentinel.exception.ResourceNotFoundException;
import com.pm.sentinel.repository.LikeRepository;
import com.pm.sentinel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class LikeService {

    private final LikeRepository likeRepository;
    private final PostService postService;
    private final ViralityService viralityService;
    private final UserRepository userRepository;

    @Transactional
    public void likePost(Long postId, LikePostRequest request) {
        // Validate post exists
        Post post = postService.findPostById(postId);

        // Validate user exists
        userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + request.getUserId()));

        // Idempotent: check if already liked
        if (likeRepository.existsByPostIdAndUserId(postId, request.getUserId())) {
            log.info("User {} already liked post {}", request.getUserId(), postId);
            return;
        }

        Like like = Like.builder()
                .post(post)
                .userId(request.getUserId())
                .build();

        likeRepository.save(like);
        log.info("User {} liked post {}", request.getUserId(), postId);

        // Update virality score: Human Like = +20
        viralityService.recordHumanLike(postId);
    }
}
