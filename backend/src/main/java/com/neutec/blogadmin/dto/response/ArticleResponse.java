package com.neutec.blogadmin.dto.response;

import com.neutec.blogadmin.entity.Article;
import com.neutec.blogadmin.entity.ArticleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleResponse {

    private Long id;
    private String title;
    private String content;
    private List<String> tags;
    private ArticleStatus status;
    private Long authorId;
    private String authorName;
    private String authorEmail;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime lastEditedAt;
    private boolean edited;
    private LocalDateTime takedownAt;

    public static ArticleResponse from(Article article) {
        return ArticleResponse.builder()
                .id(article.getId())
                .title(article.getTitle())
                .content(article.getContent())
                .tags(article.getTags() == null ? List.of() : new ArrayList<>(article.getTags()))
                .status(article.getStatus())
                .authorId(article.getAuthor().getId())
                .authorName(article.getAuthor().getName())
                .authorEmail(article.getAuthor().getEmail())
                .createdAt(article.getCreatedAt())
                .updatedAt(article.getUpdatedAt())
                .lastEditedAt(article.getLastEditedAt())
                .edited(article.getLastEditedAt() != null)
                .takedownAt(article.getTakedownAt())
                .build();
    }
}
