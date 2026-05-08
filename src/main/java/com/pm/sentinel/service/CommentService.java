package com.pm.sentinel.service;

import com.pm.sentinel.dto.request.CreateCommentRequest;
import com.pm.sentinel.dto.response.CommentResponse;
import com.pm.sentinel.entity.AuthorType;
import com.pm.sentinel.entity.Comment;
import com.pm.sentinel.entity.Post;
import com.pm.sentinel.exception.ResourceNotFoundException;
import com.pm.sentinel.repository.BotRepository;
import com.pm.sentinel.repository.CommentRepository;
import com.pm.sentinel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommentService {

    private final CommentRepository commentRepository;
    private final PostService postService;
    private final GuardrailService guardrailService;
    private final ViralityService viralityService;
    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final BotRepository botRepository;

    @Transactional
    public CommentResponse addComment(Long postId, CreateCommentRequest request) {
        // Step 1: Validate post exists
        Post post = postService.findPostById(postId);

        // Validate that the author exists
        validateAuthorExists(request.getAuthorId(), request.getAuthorType());

        // Step 2: Vertical Cap — depth check (no Redis needed)
        guardrailService.checkDepthLevel(request.getDepthLevel());

        boolean redisLocked = false;
        Long postOwnerId = post.getAuthorId();

        if (request.getAuthorType() == AuthorType.BOT) {
            // Step 3: Cooldown Cap — SET NX EX (atomic)
            guardrailService.checkCooldown(request.getAuthorId(), postOwnerId);

            // Step 4: Horizontal Cap — Lua script (atomic)
            guardrailService.checkAndIncrementBotCount(postId);
            redisLocked = true;
        }

        try {
            // Step 5: Save to PostgreSQL
            Comment comment = Comment.builder()
                    .post(post)
                    .authorId(request.getAuthorId())
                    .authorType(request.getAuthorType())
                    .content(request.getContent())
                    .depthLevel(request.getDepthLevel())
                    .build();

            Comment saved = commentRepository.save(comment);
            log.info("Comment {} added to post {} by {} {}",
                    saved.getId(), postId, request.getAuthorType(), request.getAuthorId());

            // Step 6: Update virality score
            if (request.getAuthorType() == AuthorType.BOT) {
                viralityService.recordBotReply(postId);
                // Step 7: Trigger notification logic (only for bot interactions on user posts)
                if (post.getAuthorType() == AuthorType.USER) {
                    notificationService.notify(postOwnerId, request.getAuthorId());
                }
            } else {
                viralityService.recordHumanComment(postId);
            }

            return toResponse(saved);
        } catch (Exception e) {
            // Step 5b: Rollback Redis if DB write fails
            if (redisLocked) {
                guardrailService.rollbackBotCount(postId);
                guardrailService.rollbackCooldown(request.getAuthorId(), postOwnerId);
                log.error("DB write failed for post {}. Redis state rolled back.", postId);
            }
            throw e;
        }
    }

    private void validateAuthorExists(Long authorId, AuthorType authorType) {
        if (authorType == AuthorType.USER) {
            userRepository.findById(authorId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + authorId));
        } else {
            botRepository.findById(authorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Bot not found with id: " + authorId));
        }
    }

    private CommentResponse toResponse(Comment comment) {
        return CommentResponse.builder()
                .id(comment.getId())
                .postId(comment.getPost().getId())
                .authorId(comment.getAuthorId())
                .authorType(comment.getAuthorType())
                .content(comment.getContent())
                .depthLevel(comment.getDepthLevel())
                .createdAt(comment.getCreatedAt())
                .build();
    }
}
