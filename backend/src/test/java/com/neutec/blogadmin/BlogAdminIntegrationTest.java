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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
    void fullAuthRoleVisibilityTakedownAndEditTrackingFlowShouldWork() throws Exception {
        // 1. Unauthenticated request returns 401
        mockMvc.perform(get("/api/articles"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // 2. Admin login -> JWT sub is cache key, expiresIn = 1800s
        String adminToken = loginAndExtractToken("admin@blog.com", "Admin123!", "ADMIN");
        JsonNode payloadNode = objectMapper.readTree(decodeJwtPayload(adminToken));
        assertThat(payloadNode.get("sub").asText()).startsWith("auth:session:");

        // 3. Admin visibility: sees PUBLISHED (18) + TAKEDOWN (2) = 20 articles, NO DRAFT (5)
        mockMvc.perform(get("/api/articles")
                        .param("page", "0")
                        .param("size", "10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(20));

        mockMvc.perform(get("/api/articles")
                        .param("status", "draft")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/articles/tags")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThan(0)));

        // 4. @Role(ADMIN) allows ADMIN to list & create USER; USER gets 403
        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        CreateUserRequest newUserReq = CreateUserRequest.builder()
                .name("新一般使用者")
                .email("new.user@blog.com")
                .password("NewPass123!")
                .role(UserRole.USER)
                .build();

        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newUserReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"));

        String user1Token = loginAndExtractToken("user1@blog.com", "User123!", "USER");
        String user2Token = loginAndExtractToken("user2@blog.com", "User123!", "USER");
        String newUserToken = loginAndExtractToken("new.user@blog.com", "NewPass123!", "USER");

        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token))
                .andExpect(status().isForbidden());

        // USER calling /api/articles (文章列表) only sees PUBLISHED articles from all users (18 seeded)
        mockMvc.perform(get("/api/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(18));

        // 5. ADMIN CANNOT create, edit, or delete articles (@Role(USER))
        ArticleRequest sampleReq = ArticleRequest.builder()
                .title("管理員不應可建立")
                .content("測試內容")
                .tags(List.of("Angular"))
                .status(ArticleStatus.PUBLISHED)
                .build();

        mockMvc.perform(post("/api/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleReq)))
                .andExpect(status().isForbidden());

        // 6. USER1 creates a DRAFT article -> ADMIN and USER2 cannot view it (403)
        ArticleRequest draftReq = ArticleRequest.builder()
                .title("使用者1的草稿文章")
                .content("草稿內容")
                .tags(List.of("Angular"))
                .status(ArticleStatus.DRAFT)
                .build();

        MvcResult draftResult = mockMvc.perform(post("/api/articles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(draftReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.edited").value(false))
                .andExpect(jsonPath("$.lastEditedAt").doesNotExist())
                .andReturn();

        long articleId = objectMapper.readTree(draftResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user2Token))
                .andExpect(status().isForbidden());

        // 7a. USER1 publishes own draft -> freshly published article should NOT have lastEditedAt / edited=false
        ArticleRequest publishReq = ArticleRequest.builder()
                .title("使用者1剛上架的正式文章")
                .content("正式發佈內容")
                .tags(List.of("Angular", "Spring Boot"))
                .status(ArticleStatus.PUBLISHED)
                .build();

        mockMvc.perform(put("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(publishReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("published"))
                .andExpect(jsonPath("$.edited").value(false))
                .andExpect(jsonPath("$.lastEditedAt").doesNotExist());

        // 7b. USER1 edits the already-published article -> lastEditedAt is set & edited=true; USER2 can view it, ADMIN cannot edit/delete
        ArticleRequest editPublishedReq = ArticleRequest.builder()
                .title("使用者1已發佈並編輯的文章")
                .content("更新後的正式內容")
                .tags(List.of("Angular", "Spring Boot"))
                .status(ArticleStatus.PUBLISHED)
                .build();

        mockMvc.perform(put("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(editPublishedReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("published"))
                .andExpect(jsonPath("$.edited").value(true))
                .andExpect(jsonPath("$.lastEditedAt").isNotEmpty());

        // USER2 can view published article, cannot edit or delete it
        mockMvc.perform(get("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.edited").value(true));

        mockMvc.perform(put("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(publishReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user2Token))
                .andExpect(status().isForbidden());

        // ADMIN cannot edit or delete published article
        mockMvc.perform(put("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(publishReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // 8. USER cannot takedown (403); ADMIN CAN takedown -> status=takedown & takedownAt recorded
        mockMvc.perform(patch("/api/articles/" + articleId + "/takedown")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/articles/" + articleId + "/takedown")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("takedown"))
                .andExpect(jsonPath("$.takedownAt").isNotEmpty());

        // 9. After takedown: USER2 cannot see it (403), ADMIN & USER1 CAN view it, USER1 cannot edit/republish (403), USER1 CAN delete (204)
        // Also verify /api/articles/mine and /api/articles/mine/summary for USER1 vs ADMIN (403)
        mockMvc.perform(get("/api/articles/mine")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/articles/mine/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/articles/mine/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(14))
                .andExpect(jsonPath("$.published").value(10))
                .andExpect(jsonPath("$.draft").value(2))
                .andExpect(jsonPath("$.takedown").value(2));

        mockMvc.perform(get("/api/articles/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/articles/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber())
                .andExpect(jsonPath("$.published").isNumber())
                .andExpect(jsonPath("$.takedown").isNumber());

        // Verify SQL LIKE wildcards in title search are escaped and do not match all articles
        mockMvc.perform(get("/api/articles")
                        .param("title", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/articles/mine")
                        .param("title", "_")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/articles/mine")
                        .param("status", "takedown")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user2Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("takedown"));

        mockMvc.perform(get("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("takedown"));

        mockMvc.perform(put("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(publishReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user1Token))
                .andExpect(status().isNoContent());

        // 10. Logout invalidates token immediately
        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + newUserToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + newUserToken))
                .andExpect(status().isUnauthorized());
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
