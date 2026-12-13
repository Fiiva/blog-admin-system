package com.neutec.blogadmin.service;

import com.neutec.blogadmin.dto.request.LoginRequest;
import com.neutec.blogadmin.dto.response.LoginResponse;
import com.neutec.blogadmin.dto.response.UserResponse;
import com.neutec.blogadmin.entity.User;
import com.neutec.blogadmin.exception.ResourceNotFoundException;
import com.neutec.blogadmin.exception.UnauthorizedException;
import com.neutec.blogadmin.repository.UserRepository;
import com.neutec.blogadmin.security.CustomUserDetails;
import com.neutec.blogadmin.security.JwtService;
import com.neutec.blogadmin.security.TokenSessionCache;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenSessionCache tokenSessionCache;
    private final JwtService jwtService;

    @Transactional(readOnly = true)
    public LoginResponse authenticate(LoginRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        User account = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UnauthorizedException("Email 或密碼不正確"));

        if (!passwordEncoder.matches(req.getPassword(), account.getPassword())) {
            throw new UnauthorizedException("Email 或密碼不正確");
        }

        String sessionKey = tokenSessionCache.createSession(account.getId());
        String jwtToken = jwtService.generateToken(sessionKey);

        return LoginResponse.builder()
                .token(jwtToken)
                .tokenType("Bearer")
                .expiresIn(tokenSessionCache.getTtlSeconds())
                .user(UserResponse.from(account))
                .build();
    }

    @Transactional(readOnly = true)
    public UserResponse fetchProfile(CustomUserDetails principal) {
        User account = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("找不到使用者資料"));
        return UserResponse.from(account);
    }

    public void revokeSession(CustomUserDetails principal) {
        if (principal != null) {
            tokenSessionCache.invalidate(principal.getSessionKey());
        }
    }
}
