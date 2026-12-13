package com.neutec.blogadmin.dto.request;

import com.neutec.blogadmin.entity.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateUserRequest {

    @NotBlank(message = "請輸入使用者姓名")
    @Size(max = 100, message = "姓名長度不可超過 100 字元")
    private String name;

    @NotBlank(message = "請輸入 Email")
    @Email(message = "Email 格式不正確")
    @Size(max = 150, message = "Email 長度不可超過 150 字元")
    private String email;

    @NotBlank(message = "請輸入密碼")
    @Size(min = 6, max = 100, message = "密碼長度需介於 6 至 100 字元")
    private String password;

    @NotNull(message = "請選擇帳號角色（ADMIN 或 EDITOR）")
    private UserRole role;
}
