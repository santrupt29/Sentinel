package com.pm.sentinel.dto.response;

import com.pm.sentinel.entity.AuthorType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PostResponse {

    private Long id;
    private Long authorId;
    private AuthorType authorType;
    private String content;
    private LocalDateTime createdAt;
}
