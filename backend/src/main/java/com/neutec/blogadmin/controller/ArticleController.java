package com.neutec.blogadmin.controller;

import com.neutec.blogadmin.dto.request.ArticleRequest;
import com.neutec.blogadmin.dto.response.ArticleResponse;
import com.neutec.blogadmin.dto.response.PageResponse;
import com.neutec.blogadmin.entity.UserRole;
import com.neutec.blogadmin.security.CustomUserDetails;
import com.neutec.blogadmin.security.Role;
import com.neutec.blogadmin.service.ArticleService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/articles")
@Role({UserRole.ADMIN, UserRole.EDITOR})
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Articles")
public class ArticleController {

    private final ArticleService service;

    public ArticleController(ArticleService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ArticleResponse>> list(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(service.searchArticles(title, status, page, size));
    }

    @GetMapping("/tags")
    public ResponseEntity<List<String>> listTags() {
        return ResponseEntity.ok(service.listAllTags());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ArticleResponse> detail(@PathVariable Long id) {
        return ResponseEntity.ok(service.findDetail(id));
    }

    @PostMapping
    public ResponseEntity<ArticleResponse> create(
            @Valid @RequestBody ArticleRequest body,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createArticle(body, principal));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ArticleResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ArticleRequest body,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(service.updateArticle(id, body, principal));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        service.removeArticle(id, principal);
        return ResponseEntity.noContent().build();
    }
}
