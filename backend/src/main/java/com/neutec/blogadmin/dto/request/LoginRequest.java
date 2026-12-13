package com.neutec.blogadmin.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {

    @NotBlank(message = "請輸入 Email")
    @Email(message = "Email 格式不正確")
    private String email;

    @NotBlank(message = "請輸入密碼")
    private String password;
}
