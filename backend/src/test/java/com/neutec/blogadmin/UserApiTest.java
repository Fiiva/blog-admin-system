package com.neutec.blogadmin;

import com.neutec.blogadmin.dto.request.CreateUserRequest;
import com.neutec.blogadmin.dto.request.LoginRequest;
import com.neutec.blogadmin.entity.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("User Management API 正向與反向測試")
class UserApiTest extends ApiTestSupport {

    // ==================== GET /api/users ====================

    @Test
    @DisplayName("GET /api/users [正向] 管理員可查詢所有系統帳號且不外洩密碼")
    void listUsersSuccessForAdmin() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);

        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$[*].email", hasItem(ADMIN_EMAIL)))
                .andExpect(jsonPath("$[*].email", hasItem(USER1_EMAIL)))
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/users [反向] 一般使用者回傳 403、未登入回傳 401")
    void listUsersForbiddenForUserAndUnauthorizedForGuest() throws Exception {
        String userToken = loginAs(USER1_EMAIL, USER_PASSWORD);

        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    // ==================== POST /api/users ====================

    @Test
    @DisplayName("POST /api/users [正向] 管理員可建立 USER 與 ADMIN 帳號並立即登入")
    void createUserSuccessAndCanLogin() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);

        CreateUserRequest newUser = CreateUserRequest.builder()
                .name("新測試使用者")
                .email("NewUser@blog.com")
                .password("Secret123!")
                .role(UserRole.USER)
                .build();

        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newUser)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("newuser@blog.com"))
                .andExpect(jsonPath("$.name").value("新測試使用者"))
                .andExpect(jsonPath("$.role").value("USER"));

        // 驗證新帳號可透過登入 API 取得 Token
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("newuser@blog.com", "Secret123!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    @DisplayName("POST /api/users [反向] 重複 Email 應回傳 409")
    void createUserFailsOnDuplicateEmail() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);

        CreateUserRequest duplicate = CreateUserRequest.builder()
                .name("重複帳號")
                .email("USER1@BLOG.COM")
                .password("Secret123!")
                .role(UserRole.USER)
                .build();

        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("POST /api/users [反向] 欄位驗證失敗與無效角色應回傳 400")
    void createUserFailsOnValidationErrors() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);

        CreateUserRequest invalid = CreateUserRequest.builder()
                .name("   ")
                .email("bad-email")
                .password("123")
                .role(null)
                .build();

        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.email", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.password", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.role", notNullValue()));

        String invalidRoleJson = """
                {"name":"測試","email":"role-err@blog.com","password":"Password1!","role":"SUPERADMIN"}
                """;
        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRoleJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/users [反向] 一般使用者回傳 403、未登入回傳 401")
    void createUserForbiddenForUserAndUnauthorizedForGuest() throws Exception {
        String userToken = loginAs(USER1_EMAIL, USER_PASSWORD);
        CreateUserRequest req = CreateUserRequest.builder()
                .name("測試")
                .email("unauth-create@blog.com")
                .password("Password1!")
                .role(UserRole.USER)
                .build();

        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }
}
