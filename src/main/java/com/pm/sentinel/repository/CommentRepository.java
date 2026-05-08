package com.pm.sentinel.repository;

import com.pm.sentinel.entity.AuthorType;
import com.pm.sentinel.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {

    long countByPostIdAndAuthorType(Long postId, AuthorType authorType);
}
