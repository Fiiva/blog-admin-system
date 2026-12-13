package com.neutec.blogadmin.controller;

import com.neutec.blogadmin.dto.request.CreateUserRequest;
import com.neutec.blogadmin.dto.response.UserResponse;
import com.neutec.blogadmin.entity.UserRole;
import com.neutec.blogadmin.security.Role;
import com.neutec.blogadmin.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@Role(UserRole.ADMIN)
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Account Management")
public class UserController {

    private final UserService accountService;

    public UserController(UserService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    @Operation(summary = "查詢系統所有帳號")
    public ResponseEntity<List<UserResponse>> listAccounts() {
        return ResponseEntity.ok(accountService.listAllAccounts());
    }

    @PostMapping
    @Operation(summary = "註冊新帳號（ADMIN / EDITOR）")
    public ResponseEntity<UserResponse> registerAccount(@Valid @RequestBody CreateUserRequest payload) {
        UserResponse created = accountService.createUser(payload);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
