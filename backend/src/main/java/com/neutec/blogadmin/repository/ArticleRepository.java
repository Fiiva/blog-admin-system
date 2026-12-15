package com.neutec.blogadmin.repository;

import com.neutec.blogadmin.entity.Article;
import com.neutec.blogadmin.entity.ArticleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ArticleRepository extends JpaRepository<Article, Long> {

    @Override
    @EntityGraph(attributePaths = {"author"})
    Optional<Article> findById(Long id);

    @Override
    @EntityGraph(attributePaths = {"author"})
    Page<Article> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"author"})
    Page<Article> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    @EntityGraph(attributePaths = {"author"})
    Page<Article> findByStatus(ArticleStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"author"})
    Page<Article> findByTitleContainingIgnoreCaseAndStatus(String title, ArticleStatus status, Pageable pageable);

    @Query("SELECT DISTINCT t FROM Article a JOIN a.tags t ORDER BY t ASC")
    List<String> findAllDistinctTags();
}
