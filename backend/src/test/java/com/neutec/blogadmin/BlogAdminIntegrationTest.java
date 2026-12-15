package com.neutec.blogadmin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neutec.blogadmin.dto.request.ArticleRequest;
import com.neutec.blogadmin.dto.request.CreateUserRequest;
import com.neutec.blogadmin.dto.request.LoginRequest;
import com.neutec.blogadmin.entity.ArticleStatus;
import com.neutec.blogadmin.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BlogAdminIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullAuthRoleAndArticleFlowShouldWork() throws Exception {
        // 1. Unauthenticated request returns 401
        mockMvc.perform(get("/api/articles"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // 2. Admin login returns JWT whose sub is a cache key (not userId/email) and expiresIn = 1800s (30 min)
        String adminToken = loginAndExtractToken("admin@blog.com", "Admin123!", "ADMIN");
        String jwtPayload = decodeJwtPayload(adminToken);
        JsonNode payloadNode = objectMapper.readTree(jwtPayload);
        assertThat(payloadNode.get("sub").asText()).startsWith("auth:session:");
        assertThat(jwtPayload).doesNotContain("admin@blog.com");

        // 3. Seeded 25 articles with pagination and search
        mockMvc.perform(get("/api/articles")
                        .param("page", "0")
                        .param("size", "10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content.length()").value(10));

        mockMvc.perform(get("/api/articles")
                        .param("title", "Angular")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(org.hamcrest.Matchers.greaterThan(0)));

        mockMvc.perform(get("/api/articles/tags")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThan(0)));

        // 4. @Role(ADMIN) allows ADMIN to list & create new users
        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        CreateUserRequest newEditorReq = CreateUserRequest.builder()
                .name("新編輯測試")
                .email("new.editor@blog.com")
                .password("NewPass123!")
                .role(UserRole.EDITOR)
                .build();

        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newEditorReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("new.editor@blog.com"))
                .andExpect(jsonPath("$.role").value("EDITOR"));

        // Newly created editor can login seamlessly (same unified password encoding)
        String newEditorToken = loginAndExtractToken("new.editor@blog.com", "NewPass123!", "EDITOR");

        // 5. @Role(ADMIN) blocks EDITOR from /api/users with 403
        String editor1Token = loginAndExtractToken("editor1@blog.com", "Editor123!", "EDITOR");
        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor1Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(CreateUserRequest.builder()
                                .name("Unauthorized")
                                .email("unauth@blog.com")
                                .password("Secret123!")
                                .role(UserRole.EDITOR)
                                .build())))
                .andExpect(status().isForbidden());

        // 6. Editor 1 creates an article -> updates own article (200) -> Editor 2 cannot edit/delete (403) -> Admin can delete (204)
        ArticleRequest createReq = ArticleRequest.builder()
                .title("整合測試文章")
                .content("測試內容內文")
                .tags(List.of("Angular", "CustomTag"))
                .status(ArticleStatus.DRAFT)
                .build();

        MvcResult createResult = mockMvc.perform(post("/api/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorEmail").value("editor1@blog.com"))
                .andExpect(jsonPath("$.status").value("draft"))
                .andReturn();

        long createdArticleId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        ArticleRequest updateReq = ArticleRequest.builder()
                .title("整合測試文章（已更新）")
                .content("更新後的內容")
                .tags(List.of("Angular", "Spring Boot"))
                .status(ArticleStatus.PUBLISHED)
                .build();

        // Editor 1 can update own article
        mockMvc.perform(put("/api/articles/" + createdArticleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("published"));

        // New Editor (different author) gets 403 on PUT & DELETE
        mockMvc.perform(put("/api/articles/" + createdArticleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + newEditorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/articles/" + createdArticleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + newEditorToken))
                .andExpect(status().isForbidden());

        // Admin can delete any article
        mockMvc.perform(delete("/api/articles/" + createdArticleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // 7. Logout invalidates Caffeine session immediately -> subsequent call returns 401
        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + newEditorToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + newEditorToken))
                .andExpect(status().isUnauthorized());

        // 8. Swagger OpenAPI docs endpoint is publicly accessible
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Blog Admin System API"));
    }

    private String loginAndExtractToken(String email, String password, String expectedRole) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresIn").value(1800))
                .andExpect(jsonPath("$.user.role").value(expectedRole))
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private String decodeJwtPayload(String jwt) {
        String[] parts = jwt.split("\\.");
        assertThat(parts).hasSize(3);
        byte[] decoded = Base64.getUrlDecoder().decode(parts[1]);
        return new String(decoded, StandardCharsets.UTF_8);
    }
}
