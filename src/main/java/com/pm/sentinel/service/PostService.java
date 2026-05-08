package com.pm.sentinel.service;

import com.pm.sentinel.dto.request.CreatePostRequest;
import com.pm.sentinel.dto.response.PostResponse;
import com.pm.sentinel.entity.AuthorType;
import com.pm.sentinel.entity.Post;
import com.pm.sentinel.exception.ResourceNotFoundException;
import com.pm.sentinel.repository.BotRepository;
import com.pm.sentinel.repository.PostRepository;
import com.pm.sentinel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PostService {

    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final BotRepository botRepository;

    @Transactional
    public PostResponse createPost(CreatePostRequest request) {
        // Validate that the author exists
        validateAuthorExists(request.getAuthorId(), request.getAuthorType());

        Post post = Post.builder()
                .authorId(request.getAuthorId())
                .authorType(request.getAuthorType())
                .content(request.getContent())
                .build();

        Post saved = postRepository.save(post);
        return toResponse(saved);
    }

    public Post findPostById(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));
    }

    
    // Returns the owner (human user) ID of a post.
    // If the post was created by a bot, we still return the authorId
    // (the assignment implies posts can be authored by bots too).
    
    public Long getPostOwnerId(Long postId) {
        Post post = findPostById(postId);
        return post.getAuthorId();
    }

    public AuthorType getPostAuthorType(Long postId) {
        Post post = findPostById(postId);
        return post.getAuthorType();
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

    private PostResponse toResponse(Post post) {
        return PostResponse.builder()
                .id(post.getId())
                .authorId(post.getAuthorId())
                .authorType(post.getAuthorType())
                .content(post.getContent())
                .createdAt(post.getCreatedAt())
                .build();
    }
}
