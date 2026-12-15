package com.neutec.blogadmin;

import com.neutec.blogadmin.dto.request.LoginRequest;
import com.neutec.blogadmin.security.JwtService;
import com.neutec.blogadmin.security.TokenSessionCache;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Authentication API 正向與反向測試")
class AuthApiTest extends ApiTestSupport {

    @Autowired
    private TokenSessionCache tokenSessionCache;

    @Autowired
    private JwtService jwtService;

    // ==================== POST /api/auth/login ====================

    @Test
    @DisplayName("POST /api/auth/login [正向] 管理員與一般使用者登入成功（Email 忽略大小寫）")
    void loginSuccessForAdminAndUser() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(ADMIN_EMAIL, ADMIN_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800))
                .andExpect(jsonPath("$.user.email").value(ADMIN_EMAIL))
                .andExpect(jsonPath("$.user.role").value("ADMIN"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("USER1@BLOG.COM", USER_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(USER1_EMAIL))
                .andExpect(jsonPath("$.user.role").value("USER"));
    }

    @Test
    @DisplayName("POST /api/auth/login [反向] 錯誤密碼與不存在帳號應回傳 401")
    void loginFailsWithInvalidCredentials() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(ADMIN_EMAIL, "WrongPass!"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("nobody@blog.com", USER_PASSWORD))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("POST /api/auth/login [反向] 格式錯誤、缺欄位或畸形 JSON 應回傳 400")
    void loginFailsWithValidationOrMalformedBody() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("not-an-email", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.password", notNullValue()));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    // ==================== GET /api/auth/me ====================

    @Test
    @DisplayName("GET /api/auth/me [正向] 攜帶有效 Token 取得個人資訊並續期")
    void meSuccessWithValidToken() throws Exception {
        String token = loginAs(USER1_EMAIL, USER_PASSWORD);

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(USER1_EMAIL))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    @DisplayName("GET /api/auth/me [反向] 未帶 Token、偽造 Token 或 Session 過期應回傳 401")
    void meFailsWithoutOrWithInvalidOrExpiredToken() throws Exception {
        // 未帶 Token
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // 偽造 / 無法驗簽的 JWT
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());

        // Caffeine Session 已過期或被移除
        String token = loginAs(USER2_EMAIL, USER_PASSWORD);
        String sessionKey = jwtService.extractCacheKey(token).orElseThrow();
        tokenSessionCache.invalidate(sessionKey);

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    // ==================== POST /api/auth/logout ====================

    @Test
    @DisplayName("POST /api/auth/logout [正向] 登出回傳 204 且原 Token 立即失效")
    void logoutRevokesSessionImmediately() throws Exception {
        String token = loginAs(USER1_EMAIL, USER_PASSWORD);

        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/auth/logout [反向] 未登入呼叫登出應回傳 401")
    void logoutFailsWithoutToken() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized());
    }
}
