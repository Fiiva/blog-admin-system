package com.neutec.blogadmin.controller;

import com.neutec.blogadmin.dto.request.ArticleRequest;
import com.neutec.blogadmin.dto.response.AdminArticleSummaryResponse;
import com.neutec.blogadmin.dto.response.ArticleResponse;
import com.neutec.blogadmin.dto.response.MyArticleSummaryResponse;
import com.neutec.blogadmin.dto.response.PageResponse;
import com.neutec.blogadmin.entity.UserRole;
import com.neutec.blogadmin.security.CustomUserDetails;
import com.neutec.blogadmin.security.Role;
import com.neutec.blogadmin.service.ArticleService;
import io.swagger.v3.oas.annotations.Operation;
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
@Role({UserRole.ADMIN, UserRole.USER})
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Articles")
public class ArticleController {

    private final ArticleService service;

    public ArticleController(ArticleService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "分頁查詢文章（依角色自動過濾可見範圍）")
    public ResponseEntity<PageResponse<ArticleResponse>> list(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(service.searchArticles(title, status, page, size, principal));
    }

    @GetMapping("/tags")
    @Operation(summary = "取得系統既有標籤清單")
    public ResponseEntity<List<String>> listTags() {
        return ResponseEntity.ok(service.listAllTags());
    }

    @GetMapping("/summary")
    @Role(UserRole.ADMIN)
    @Operation(summary = "取得全站文章狀態統計摘要（含已發佈與已下架，僅限管理員）")
    public ResponseEntity<AdminArticleSummaryResponse> adminSummary() {
        return ResponseEntity.ok(service.getAdminSummary());
    }

    @GetMapping("/mine")
    @Role(UserRole.USER)
    @Operation(summary = "分頁查詢我的文章（含已發佈、草稿、已下架，僅限一般使用者）")
    public ResponseEntity<PageResponse<ArticleResponse>> listMine(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(service.searchMyArticles(title, status, page, size, principal));
    }

    @GetMapping("/mine/summary")
    @Role(UserRole.USER)
    @Operation(summary = "取得我的文章各狀態統計摘要（僅限一般使用者）")
    public ResponseEntity<MyArticleSummaryResponse> mySummary(
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(service.getMySummary(principal));
    }

    @GetMapping("/{id}")
    @Operation(summary = "取得單篇文章詳情（依角色檢核可見權限）")
    public ResponseEntity<ArticleResponse> detail(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(service.findDetail(id, principal));
    }

    @PostMapping
    @Role(UserRole.USER)
    @Operation(summary = "新增文章（僅限一般使用者）")
    public ResponseEntity<ArticleResponse> create(
            @Valid @RequestBody ArticleRequest body,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createArticle(body, principal));
    }

    @PutMapping("/{id}")
    @Role(UserRole.USER)
    @Operation(summary = "編輯自己的文章並記錄最後編輯時間（僅限一般使用者，不可編輯已下架文章）")
    public ResponseEntity<ArticleResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ArticleRequest body,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(service.updateArticle(id, body, principal));
    }

    @DeleteMapping("/{id}")
    @Role(UserRole.USER)
    @Operation(summary = "刪除自己的文章（僅限一般使用者）")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        service.removeArticle(id, principal);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/takedown")
    @Role(UserRole.ADMIN)
    @Operation(summary = "下架已發佈文章並記錄下架時間（僅限管理員）")
    public ResponseEntity<ArticleResponse> takedown(@PathVariable Long id) {
        return ResponseEntity.ok(service.takedownArticle(id));
    }
}
