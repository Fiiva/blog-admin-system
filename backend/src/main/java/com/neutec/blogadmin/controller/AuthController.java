package com.neutec.blogadmin.controller;

import com.neutec.blogadmin.dto.request.LoginRequest;
import com.neutec.blogadmin.dto.response.LoginResponse;
import com.neutec.blogadmin.dto.response.UserResponse;
import com.neutec.blogadmin.entity.UserRole;
import com.neutec.blogadmin.security.CustomUserDetails;
import com.neutec.blogadmin.security.Role;
import com.neutec.blogadmin.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "登入、登出與個人資訊驗證")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "使用者登入", description = "驗證帳密後建立 30 分鐘滑動過期的 Caffeine Session 並核發 JWT")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        return ResponseEntity.ok(authService.authenticate(req));
    }

    @GetMapping("/me")
    @Role({UserRole.ADMIN, UserRole.EDITOR})
    @SecurityRequirement(name = "BearerAuth")
    @Operation(summary = "取得目前登入者資料", description = "解析 JWT 並自 Caffeine Retouch 刷新 30 分鐘效期")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(authService.fetchProfile(principal));
    }

    @PostMapping("/logout")
    @Role({UserRole.ADMIN, UserRole.EDITOR})
    @SecurityRequirement(name = "BearerAuth")
    @Operation(summary = "使用者登出", description = "移除 Caffeine 中對應的 Session Key 使 Token 立即失效")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal CustomUserDetails principal) {
        authService.revokeSession(principal);
        return ResponseEntity.noContent().build();
    }
}
