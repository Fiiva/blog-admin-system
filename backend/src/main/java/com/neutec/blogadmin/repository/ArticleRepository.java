package com.neutec.blogadmin.repository;

import com.neutec.blogadmin.entity.Article;
import com.neutec.blogadmin.entity.ArticleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ArticleRepository extends JpaRepository<Article, Long>, JpaSpecificationExecutor<Article> {

    @Override
    @EntityGraph(attributePaths = {"author"})
    Optional<Article> findById(Long id);

    @Override
    @EntityGraph(attributePaths = {"author"})
    Page<Article> findAll(Specification<Article> spec, Pageable pageable);

    @Query("SELECT DISTINCT t FROM Article a JOIN a.tags t ORDER BY t ASC")
    List<String> findAllDistinctTags();

    long countByAuthorId(Long authorId);

    long countByAuthorIdAndStatus(Long authorId, ArticleStatus status);

    long countByStatus(ArticleStatus status);
}
