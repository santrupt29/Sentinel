package com.pm.sentinel.controller;

import com.pm.sentinel.dto.request.CreatePostRequest;
import com.pm.sentinel.dto.request.LikePostRequest;
import com.pm.sentinel.dto.response.PostResponse;
import com.pm.sentinel.service.LikeService;
import com.pm.sentinel.service.PostService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;
    private final LikeService likeService;

    @PostMapping
    public ResponseEntity<PostResponse> createPost(@Valid @RequestBody CreatePostRequest request) {
        PostResponse response = postService.createPost(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{postId}/like")
    public ResponseEntity<Void> likePost(
            @PathVariable Long postId,
            @Valid @RequestBody LikePostRequest request) {
        likeService.likePost(postId, request);
        return ResponseEntity.ok().build();
    }
}
