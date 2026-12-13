package com.neutec.blogadmin.service;

import com.neutec.blogadmin.dto.request.CreateUserRequest;
import com.neutec.blogadmin.dto.response.UserResponse;
import com.neutec.blogadmin.entity.User;
import com.neutec.blogadmin.exception.DuplicateResourceException;
import com.neutec.blogadmin.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public User registerAccount(CreateUserRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("此 Email 已被註冊：" + email);
        }

        User account = User.builder()
                .name(req.getName().trim())
                .email(email)
                .password(passwordEncoder.encode(req.getPassword()))
                .role(req.getRole())
                .build();

        return userRepository.save(account);
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest req) {
        return UserResponse.from(registerAccount(req));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listAllAccounts() {
        return userRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt", "id"))
                .stream()
                .map(UserResponse::from)
                .toList();
    }
}
