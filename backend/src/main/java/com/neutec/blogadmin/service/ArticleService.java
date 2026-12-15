package com.neutec.blogadmin.service;

import com.neutec.blogadmin.dto.request.ArticleRequest;
import com.neutec.blogadmin.dto.response.ArticleResponse;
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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ArticleService {

    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<ArticleResponse> searchArticles(String keyword, String statusText, int page, int size) {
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

        Page<Article> queryPage;
        if (!titleFilter.isEmpty() && statusFilter != null) {
            queryPage = articleRepository.findByTitleContainingIgnoreCaseAndStatus(titleFilter, statusFilter, pageable);
        } else if (!titleFilter.isEmpty()) {
            queryPage = articleRepository.findByTitleContainingIgnoreCase(titleFilter, pageable);
        } else if (statusFilter != null) {
            queryPage = articleRepository.findByStatus(statusFilter, pageable);
        } else {
            queryPage = articleRepository.findAll(pageable);
        }

        return PageResponse.from(queryPage, ArticleResponse::from);
    }

    @Transactional(readOnly = true)
    public ArticleResponse findDetail(Long articleId) {
        return ArticleResponse.from(requireArticle(articleId));
    }

    @Transactional(readOnly = true)
    public List<String> listAllTags() {
        return articleRepository.findAllDistinctTags();
    }

    @Transactional
    public ArticleResponse createArticle(ArticleRequest req, CustomUserDetails principal) {
        User author = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("找不到當前登入者資料"));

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
        verifyModifyPermission(entity, principal);

        entity.setTitle(req.getTitle().trim());
        entity.setContent(req.getContent().trim());
        entity.setTags(sanitizeTags(req.getTags()));
        entity.setStatus(req.getStatus());

        return ArticleResponse.from(articleRepository.save(entity));
    }

    @Transactional
    public void removeArticle(Long articleId, CustomUserDetails principal) {
        Article entity = requireArticle(articleId);
        verifyModifyPermission(entity, principal);
        articleRepository.delete(entity);
    }

    private Article requireArticle(Long articleId) {
        return articleRepository.findById(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("找不到指定的文章（ID: " + articleId + "）"));
    }

    private void verifyModifyPermission(Article entity, CustomUserDetails principal) {
        if (principal.getRole() == UserRole.ADMIN) {
            return;
        }
        if (!entity.getAuthor().getId().equals(principal.getId())) {
            throw new ForbiddenOperationException("權限不足：編輯者僅能編輯或刪除自己建立的文章");
        }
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
