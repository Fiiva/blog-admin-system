package com.neutec.blogadmin.service;

import com.neutec.blogadmin.dto.request.ArticleRequest;
import com.neutec.blogadmin.dto.response.AdminArticleSummaryResponse;
import com.neutec.blogadmin.dto.response.ArticleResponse;
import com.neutec.blogadmin.dto.response.MyArticleSummaryResponse;
import com.neutec.blogadmin.dto.response.PageResponse;
import com.neutec.blogadmin.entity.Article;
import com.neutec.blogadmin.entity.ArticleStatus;
import com.neutec.blogadmin.entity.User;
import com.neutec.blogadmin.entity.UserRole;
import com.neutec.blogadmin.exception.ForbiddenOperationException;
import com.neutec.blogadmin.exception.ResourceNotFoundException;
import com.neutec.blogadmin.repository.ArticleRepository;
import com.neutec.blogadmin.repository.UserRepository;
import com.neutec.blogadmin.security.CustomUserDetails;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ArticleService {

    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<ArticleResponse> searchArticles(
            String keyword,
            String statusText,
            int page,
            int size,
            CustomUserDetails principal) {

        int clampedPage = Math.max(page, 0);
        int clampedSize = Math.min(Math.max(size, 1), 50);
        Pageable pageable = PageRequest.of(
                clampedPage,
                clampedSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );

        String titleFilter = (keyword == null) ? "" : keyword.trim();
        ArticleStatus statusFilter = (statusText == null || statusText.isBlank())
                ? null
                : ArticleStatus.fromValue(statusText);

        Specification<Article> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (principal.getRole() == UserRole.ADMIN) {
                predicates.add(root.get("status").in(ArticleStatus.PUBLISHED, ArticleStatus.TAKEDOWN));
            } else {
                // 一般使用者於「文章列表」僅查看所有使用者已發佈的文章；草稿與已下架集中於「我的文章」(/api/articles/mine)
                predicates.add(cb.equal(root.get("status"), ArticleStatus.PUBLISHED));
            }

            if (!titleFilter.isEmpty()) {
                predicates.add(cb.like(cb.lower(root.get("title")), toContainsLikePattern(titleFilter), '\\'));
            }

            if (statusFilter != null) {
                predicates.add(cb.equal(root.get("status"), statusFilter));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Article> queryPage = articleRepository.findAll(spec, pageable);
        return PageResponse.from(queryPage, ArticleResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<ArticleResponse> searchMyArticles(
            String keyword,
            String statusText,
            int page,
            int size,
            CustomUserDetails principal) {

        int clampedPage = Math.max(page, 0);
        int clampedSize = Math.min(Math.max(size, 1), 50);
        Pageable pageable = PageRequest.of(
                clampedPage,
                clampedSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );

        String titleFilter = (keyword == null) ? "" : keyword.trim();
        ArticleStatus statusFilter = (statusText == null || statusText.isBlank())
                ? null
                : ArticleStatus.fromValue(statusText);

        Specification<Article> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("author").get("id"), principal.getId()));

            if (!titleFilter.isEmpty()) {
                predicates.add(cb.like(cb.lower(root.get("title")), toContainsLikePattern(titleFilter), '\\'));
            }
            if (statusFilter != null) {
                predicates.add(cb.equal(root.get("status"), statusFilter));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Article> queryPage = articleRepository.findAll(spec, pageable);
        return PageResponse.from(queryPage, ArticleResponse::from);
    }

    @Transactional(readOnly = true)
    public MyArticleSummaryResponse getMySummary(CustomUserDetails principal) {
        Long authorId = principal.getId();
        return MyArticleSummaryResponse.builder()
                .total(articleRepository.countByAuthorId(authorId))
                .published(articleRepository.countByAuthorIdAndStatus(authorId, ArticleStatus.PUBLISHED))
                .draft(articleRepository.countByAuthorIdAndStatus(authorId, ArticleStatus.DRAFT))
                .takedown(articleRepository.countByAuthorIdAndStatus(authorId, ArticleStatus.TAKEDOWN))
                .build();
    }

    @Transactional(readOnly = true)
    public AdminArticleSummaryResponse getAdminSummary() {
        long published = articleRepository.countByStatus(ArticleStatus.PUBLISHED);
        long takedown = articleRepository.countByStatus(ArticleStatus.TAKEDOWN);
        return AdminArticleSummaryResponse.builder()
                .total(published + takedown)
                .published(published)
                .takedown(takedown)
                .build();
    }

    @Transactional(readOnly = true)
    public ArticleResponse findDetail(Long articleId, CustomUserDetails principal) {
        Article entity = requireArticle(articleId);
        verifyViewPermission(entity, principal);
        return ArticleResponse.from(entity);
    }

    @Transactional(readOnly = true)
    public List<String> listAllTags() {
        return articleRepository.findAllDistinctTags();
    }

    @Transactional
    public ArticleResponse createArticle(ArticleRequest req, CustomUserDetails principal) {
        if (req.getStatus() == ArticleStatus.TAKEDOWN) {
            throw new IllegalArgumentException("新增文章的發佈狀態僅限 draft 或 published");
        }

        User author = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("找不到當前登入者資料"));
        if (author.getRole() == UserRole.ADMIN) {
            throw new ForbiddenOperationException("管理員不可建立文章");
        }

        Article entity = Article.builder()
                .title(req.getTitle().trim())
                .content(req.getContent().trim())
                .tags(sanitizeTags(req.getTags()))
                .status(req.getStatus())
                .author(author)
                .build();

        return ArticleResponse.from(articleRepository.save(entity));
    }

    @Transactional
    public ArticleResponse updateArticle(Long articleId, ArticleRequest req, CustomUserDetails principal) {
        Article entity = requireArticle(articleId);
        verifyAuthorOwnership(entity, principal);

        if (entity.getStatus() == ArticleStatus.TAKEDOWN) {
            throw new ForbiddenOperationException("此文章已被管理員下架，無法編輯或重新上架");
        }
        if (req.getStatus() == ArticleStatus.TAKEDOWN) {
            throw new IllegalArgumentException("無法透過編輯將文章設為已下架狀態");
        }
        if (entity.getStatus() == ArticleStatus.PUBLISHED && req.getStatus() == ArticleStatus.DRAFT) {
            throw new IllegalArgumentException("已發佈的文章不可改回草稿狀態");
        }

        ArticleStatus previousStatus = entity.getStatus();
        entity.setTitle(req.getTitle().trim());
        entity.setContent(req.getContent().trim());
        entity.setTags(sanitizeTags(req.getTags()));
        entity.setStatus(req.getStatus());

        if (previousStatus == ArticleStatus.DRAFT && req.getStatus() == ArticleStatus.PUBLISHED) {
            // 從草稿發佈上架不計入已編輯時間，避免剛上架即顯示「已編輯」
            entity.setLastEditedAt(null);
        } else {
            entity.setLastEditedAt(LocalDateTime.now());
        }

        return ArticleResponse.from(articleRepository.save(entity));
    }

    @Transactional
    public void removeArticle(Long articleId, CustomUserDetails principal) {
        Article entity = requireArticle(articleId);
        verifyAuthorOwnership(entity, principal);
        articleRepository.delete(entity);
    }

    @Transactional
    public ArticleResponse takedownArticle(Long articleId) {
        Article entity = requireArticle(articleId);
        if (entity.getStatus() == ArticleStatus.TAKEDOWN) {
            throw new IllegalArgumentException("此文章目前已經處於下架狀態");
        }
        if (entity.getStatus() != ArticleStatus.PUBLISHED) {
            throw new IllegalArgumentException("僅可對已發佈的文章執行下架操作");
        }

        entity.setStatus(ArticleStatus.TAKEDOWN);
        entity.setTakedownAt(LocalDateTime.now());
        return ArticleResponse.from(articleRepository.save(entity));
    }

    private Article requireArticle(Long articleId) {
        return articleRepository.findById(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("找不到指定的文章（ID: " + articleId + "）"));
    }

    private void verifyViewPermission(Article entity, CustomUserDetails principal) {
        if (principal.getRole() == UserRole.ADMIN) {
            if (entity.getStatus() == ArticleStatus.DRAFT) {
                throw new ForbiddenOperationException("權限不足：管理員無法檢視草稿文章");
            }
            return;
        }

        boolean isOwner = entity.getAuthor().getId().equals(principal.getId());
        if (!isOwner && entity.getStatus() != ArticleStatus.PUBLISHED) {
            throw new ForbiddenOperationException("權限不足：您無法檢視他人未發佈或已下架的文章");
        }
    }

    private void verifyAuthorOwnership(Article entity, CustomUserDetails principal) {
        if (!entity.getAuthor().getId().equals(principal.getId())) {
            throw new ForbiddenOperationException("權限不足：僅文章建立者可編輯或刪除此文章");
        }
    }

    private String toContainsLikePattern(String keyword) {
        String escaped = keyword.toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private Set<String> sanitizeTags(List<String> inputTags) {
        Set<String> result = new LinkedHashSet<>();
        if (inputTags != null) {
            for (String item : inputTags) {
                if (item != null && !item.isBlank()) {
                    result.add(item.trim());
                }
            }
        }
        return result;
    }
}
