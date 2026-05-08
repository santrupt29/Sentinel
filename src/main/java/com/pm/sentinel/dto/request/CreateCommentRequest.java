package com.pm.sentinel.dto.request;

import com.pm.sentinel.entity.AuthorType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateCommentRequest {

    @NotNull(message = "Author ID is required")
    private Long authorId;

    @NotNull(message = "Author type is required")
    private AuthorType authorType;

    @NotBlank(message = "Content cannot be blank")
    private String content;

    @NotNull(message = "Depth level is required")
    @Min(value = 1, message = "Depth level must be at least 1")
    private Integer depthLevel;
}
