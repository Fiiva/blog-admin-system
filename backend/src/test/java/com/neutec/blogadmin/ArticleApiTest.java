package com.neutec.blogadmin;

import com.fasterxml.jackson.databind.JsonNode;
import com.neutec.blogadmin.dto.request.ArticleRequest;
import com.neutec.blogadmin.entity.ArticleStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.in;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Articles API 全部端點正向與反向測試")
class ArticleApiTest extends ApiTestSupport {

    // ==================== GET /api/articles ====================

    @Test
    @DisplayName("GET /api/articles [正向] ADMIN 僅見已發佈與已下架、USER 僅見已發佈，並支援篩選搜尋與分頁")
    void listArticlesVisibilityFilteringSearchAndPagination() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);

        createArticle(user1Token, "UniqueSearchTitle-Alpha", "內容", List.of("Spring Boot"), ArticleStatus.PUBLISHED);
        createArticle(user1Token, "UniqueSearchTitle-Draft", "草稿內容", List.of("Draft"), ArticleStatus.DRAFT);

        // ADMIN 全部清單只包含 published 與 takedown，不含 draft
        mockMvc.perform(get("/api/articles")
                        .param("size", "50")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].status", everyItem(in(List.of("published", "takedown")))));

        // ADMIN 依 status=takedown 篩選
        mockMvc.perform(get("/api/articles")
                        .param("status", "takedown")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].status", everyItem(is("takedown"))));

        // USER 僅見全站 published（不含草稿與下架）
        mockMvc.perform(get("/api/articles")
                        .param("size", "50")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].status", everyItem(is("published"))));

        // 依標題關鍵字搜尋 + 分頁邊界值自動校正 (page=-1, size=200)
        mockMvc.perform(get("/api/articles")
                        .param("title", "uniquesearchtitle")
                        .param("page", "-1")
                        .param("size", "200")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("UniqueSearchTitle-Alpha"));
    }

    @Test
    @DisplayName("GET /api/articles [反向] 未登入 401、無效狀態 400、LIKE 萬用字元應跳脫")
    void listArticlesNegativeCases() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);

        mockMvc.perform(get("/api/articles"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/articles")
                        .param("status", "unknown_status")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/articles")
                        .param("title", "%")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/articles")
                        .param("title", "_")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    // ==================== GET /api/articles/summary ====================

    @Test
    @DisplayName("GET /api/articles/summary [正向] ADMIN 取得全站已發佈與已下架統計摘要")
    void adminSummarySuccess() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);

        MvcResult result = mockMvc.perform(get("/api/articles/summary")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published", greaterThan(0)))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.get("total").asLong())
                .isEqualTo(json.get("published").asLong() + json.get("takedown").asLong());
    }

    @Test
    @DisplayName("GET /api/articles/summary [反向] USER 回傳 403、未登入回傳 401")
    void adminSummaryNegativeCases() throws Exception {
        String userToken = loginAs(USER1_EMAIL, USER_PASSWORD);

        mockMvc.perform(get("/api/articles/summary")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/articles/summary"))
                .andExpect(status().isUnauthorized());
    }

    // ==================== GET /api/articles/mine ====================

    @Test
    @DisplayName("GET /api/articles/mine [正向] USER 查詢自己的全部文章並支援狀態篩選與標題搜尋")
    void listMineSuccess() throws Exception {
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);
        createArticle(user1Token, "MyPrivateDraft-XYZ", "草稿", List.of("Test"), ArticleStatus.DRAFT);

        mockMvc.perform(get("/api/articles/mine")
                        .param("status", "draft")
                        .param("title", "MyPrivateDraft-XYZ")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].status").value("draft"))
                .andExpect(jsonPath("$.content[0].authorEmail").value(USER1_EMAIL));
    }

    @Test
    @DisplayName("GET /api/articles/mine [反向] ADMIN 403、未登入 401、無效狀態 400、萬用字元跳脫")
    void listMineNegativeCases() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);

        mockMvc.perform(get("/api/articles/mine")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/articles/mine"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/articles/mine")
                        .param("status", "bogus")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/articles/mine")
                        .param("title", "%")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    // ==================== GET /api/articles/mine/summary ====================

    @Test
    @DisplayName("GET /api/articles/mine/summary [正向] USER 取得個人各狀態筆數加總一致")
    void mySummarySuccess() throws Exception {
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);

        MvcResult result = mockMvc.perform(get("/api/articles/mine/summary")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.get("total").asLong())
                .isEqualTo(json.get("published").asLong()
                        + json.get("draft").asLong()
                        + json.get("takedown").asLong());
    }

    @Test
    @DisplayName("GET /api/articles/mine/summary [反向] ADMIN 403、未登入 401")
    void mySummaryNegativeCases() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);

        mockMvc.perform(get("/api/articles/mine/summary")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/articles/mine/summary"))
                .andExpect(status().isUnauthorized());
    }

    // ==================== GET /api/articles/tags ====================

    @Test
    @DisplayName("GET /api/articles/tags [正向與反向] 登入者皆可取得標籤清單，未登入回傳 401")
    void listTagsPositiveAndNegative() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String userToken = loginAs(USER1_EMAIL, USER_PASSWORD);

        createArticle(userToken, "TagCheck", "內容", List.of("UniqueTag2026"), ArticleStatus.PUBLISHED);

        mockMvc.perform(get("/api/articles/tags")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItem("UniqueTag2026")));

        mockMvc.perform(get("/api/articles/tags")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItem("UniqueTag2026")));

        mockMvc.perform(get("/api/articles/tags"))
                .andExpect(status().isUnauthorized());
    }

    // ==================== GET /api/articles/{id} ====================

    @Test
    @DisplayName("GET /api/articles/{id} [正向] 作者、他人與管理員依可見範圍檢視詳情")
    void getArticleDetailPositiveCases() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);
        String user2Token = loginAs(USER2_EMAIL, USER_PASSWORD);

        long draftId = createArticle(user1Token, "User1 Draft", "草稿內容", List.of("Draft"), ArticleStatus.DRAFT);
        long pubId = createArticle(user1Token, "User1 Published", "發佈內容", List.of("Pub"), ArticleStatus.PUBLISHED);

        // 作者可看自己的草稿
        mockMvc.perform(get("/api/articles/" + draftId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("User1 Draft"));

        // 他人與管理員可看已發佈文章
        mockMvc.perform(get("/api/articles/" + pubId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user2Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("User1 Published"));

        mockMvc.perform(get("/api/articles/" + pubId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk());

        // 下架後作者與管理員仍可檢視
        mockMvc.perform(patch("/api/articles/" + pubId + "/takedown")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/articles/" + pubId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("takedown"));

        mockMvc.perform(get("/api/articles/" + pubId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("takedown"));
    }

    @Test
    @DisplayName("GET /api/articles/{id} [反向] 權限不足 403、不存在 404、非法 ID 400、未登入 401")
    void getArticleDetailNegativeCases() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);
        String user2Token = loginAs(USER2_EMAIL, USER_PASSWORD);

        long draftId = createArticle(user1Token, "Secret Draft", "草稿", List.of(), ArticleStatus.DRAFT);
        long pubId = createArticle(user1Token, "Will Be Takedown", "發佈", List.of(), ArticleStatus.PUBLISHED);
        mockMvc.perform(patch("/api/articles/" + pubId + "/takedown")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk());

        // 他人不可看草稿與已下架文章
        mockMvc.perform(get("/api/articles/" + draftId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user2Token)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/articles/" + pubId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user2Token)))
                .andExpect(status().isForbidden());

        // 管理員不可看草稿
        mockMvc.perform(get("/api/articles/" + draftId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden());

        // 不存在 ID -> 404
        mockMvc.perform(get("/api/articles/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isNotFound());

        // 非數字 ID -> 400
        mockMvc.perform(get("/api/articles/not-a-number")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isBadRequest());

        // 未登入 -> 401
        mockMvc.perform(get("/api/articles/" + pubId))
                .andExpect(status().isUnauthorized());
    }

    // ==================== POST /api/articles ====================

    @Test
    @DisplayName("POST /api/articles [正向] USER 可建立文章並自動去重與 trim 標籤")
    void createArticlePositive() throws Exception {
        String userToken = loginAs(USER1_EMAIL, USER_PASSWORD);

        ArticleRequest req = ArticleRequest.builder()
                .title("  新文章標題  ")
                .content("  新文章正文  ")
                .tags(List.of("  Angular ", "Angular", "Spring Boot"))
                .status(ArticleStatus.PUBLISHED)
                .build();

        mockMvc.perform(post("/api/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("新文章標題"))
                .andExpect(jsonPath("$.content").value("新文章正文"))
                .andExpect(jsonPath("$.tags.length()").value(2))
                .andExpect(jsonPath("$.status").value("published"))
                .andExpect(jsonPath("$.edited").value(false));
    }

    @Test
    @DisplayName("POST /api/articles [反向] ADMIN 403、狀態為 takedown 400、驗證失敗 400、未登入 401")
    void createArticleNegativeCases() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String userToken = loginAs(USER1_EMAIL, USER_PASSWORD);

        ArticleRequest validReq = ArticleRequest.builder()
                .title("管理員不可新增")
                .content("內容")
                .tags(List.of("Test"))
                .status(ArticleStatus.PUBLISHED)
                .build();

        mockMvc.perform(post("/api/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isForbidden());

        ArticleRequest takedownReq = ArticleRequest.builder()
                .title("直接下架")
                .content("內容")
                .status(ArticleStatus.TAKEDOWN)
                .build();

        mockMvc.perform(post("/api/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(takedownReq)))
                .andExpect(status().isBadRequest());

        ArticleRequest blankReq = ArticleRequest.builder()
                .title("   ")
                .content("   ")
                .status(null)
                .build();

        mockMvc.perform(post("/api/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blankReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.content", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.status", notNullValue()));

        mockMvc.perform(post("/api/articles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isUnauthorized());
    }

    // ==================== PUT /api/articles/{id} ====================

    @Test
    @DisplayName("PUT /api/articles/{id} [正向] 草稿初次上架不記編輯時間；已發佈文章再編輯才記錄 lastEditedAt 與 edited=true")
    void updateArticlePositive() throws Exception {
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);
        long id = createArticle(user1Token, "原始草稿標題", "原始內容", List.of("A"), ArticleStatus.DRAFT);

        // 草稿上架 -> 不應有 lastEditedAt，edited 應為 false
        ArticleRequest publishReq = ArticleRequest.builder()
                .title("正式上架標題")
                .content("正式上架內容")
                .tags(List.of("B"))
                .status(ArticleStatus.PUBLISHED)
                .build();

        mockMvc.perform(put("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(publishReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("正式上架標題"))
                .andExpect(jsonPath("$.status").value("published"))
                .andExpect(jsonPath("$.edited").value(false))
                .andExpect(jsonPath("$.lastEditedAt").doesNotExist());

        // 已發佈文章再次編輯 -> 應寫入 lastEditedAt 且 edited=true
        ArticleRequest updateReq = ArticleRequest.builder()
                .title("更新後標題")
                .content("更新後內容")
                .tags(List.of("B", "C"))
                .status(ArticleStatus.PUBLISHED)
                .build();

        mockMvc.perform(put("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("更新後標題"))
                .andExpect(jsonPath("$.status").value("published"))
                .andExpect(jsonPath("$.edited").value(true))
                .andExpect(jsonPath("$.lastEditedAt").isNotEmpty());
    }

    @Test
    @DisplayName("PUT /api/articles/{id} [正向與反向] 草稿先編輯再上架會清除編輯時間，上架後不可改回草稿")
    void editedDraftClearedOnPublishAndCannotRevertToDraft() throws Exception {
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);
        long id = createArticle(user1Token, "草稿初版", "初版內容", List.of("Draft"), ArticleStatus.DRAFT);

        // 1. 草稿階段修改並維持草稿 -> 記錄草稿期編輯時間
        ArticleRequest reviseDraftReq = ArticleRequest.builder()
                .title("草稿修訂版")
                .content("修訂後草稿內容")
                .tags(List.of("Draft"))
                .status(ArticleStatus.DRAFT)
                .build();

        mockMvc.perform(put("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviseDraftReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("draft"))
                .andExpect(jsonPath("$.edited").value(true))
                .andExpect(jsonPath("$.lastEditedAt").isNotEmpty());

        // 2. 修訂過的草稿正式上架 -> 必須清除 lastEditedAt 且 edited=false
        ArticleRequest publishReq = ArticleRequest.builder()
                .title("草稿修訂版")
                .content("修訂後草稿內容")
                .tags(List.of("Draft"))
                .status(ArticleStatus.PUBLISHED)
                .build();

        mockMvc.perform(put("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(publishReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("published"))
                .andExpect(jsonPath("$.edited").value(false))
                .andExpect(jsonPath("$.lastEditedAt").doesNotExist());

        // 3. 已發佈文章嘗試改回草稿 -> 400 Bad Request
        mockMvc.perform(put("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviseDraftReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("已發佈的文章不可改回草稿狀態"));
    }

    @Test
    @DisplayName("PUT /api/articles/{id} [反向] ADMIN 403、他人文章 403、已下架文章 403、已發佈改回草稿 400、設為 takedown 400、不存在 404、驗證失敗 400、未登入 401")
    void updateArticleNegativeCases() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);
        String user2Token = loginAs(USER2_EMAIL, USER_PASSWORD);

        long id = createArticle(user1Token, "可編輯文章", "內容", List.of(), ArticleStatus.PUBLISHED);
        ArticleRequest req = ArticleRequest.builder()
                .title("嘗試修改")
                .content("嘗試內容")
                .status(ArticleStatus.PUBLISHED)
                .build();

        // ADMIN 不可編輯
        mockMvc.perform(put("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        // 他人不可編輯
        mockMvc.perform(put("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user2Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        // 不可透過編輯設為 takedown
        ArticleRequest takedownReq = ArticleRequest.builder()
                .title("嘗試下架")
                .content("內容")
                .status(ArticleStatus.TAKEDOWN)
                .build();
        mockMvc.perform(put("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(takedownReq)))
                .andExpect(status().isBadRequest());

        // 已發佈文章不可改回草稿 -> 400
        ArticleRequest revertDraftReq = ArticleRequest.builder()
                .title("嘗試退回草稿")
                .content("內容")
                .status(ArticleStatus.DRAFT)
                .build();
        mockMvc.perform(put("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(revertDraftReq)))
                .andExpect(status().isBadRequest());

        // 欄位驗證失敗 -> 400
        ArticleRequest blankReq = ArticleRequest.builder()
                .title(" ")
                .content(" ")
                .status(ArticleStatus.PUBLISHED)
                .build();
        mockMvc.perform(put("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blankReq)))
                .andExpect(status().isBadRequest());

        // 管理員下架後作者不可編輯 -> 403
        mockMvc.perform(patch("/api/articles/" + id + "/takedown")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        // 不存在 ID -> 404
        mockMvc.perform(put("/api/articles/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());

        // 未登入 -> 401
        mockMvc.perform(put("/api/articles/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    // ==================== DELETE /api/articles/{id} ====================

    @Test
    @DisplayName("DELETE /api/articles/{id} [正向] 作者可刪除自己的文章（含已下架文章）")
    void deleteArticlePositive() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);

        long id = createArticle(user1Token, "待刪文章", "內容", List.of(), ArticleStatus.PUBLISHED);
        mockMvc.perform(patch("/api/articles/" + id + "/takedown")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/articles/{id} [反向] ADMIN 403、他人文章 403、不存在 404、未登入 401")
    void deleteArticleNegativeCases() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);
        String user2Token = loginAs(USER2_EMAIL, USER_PASSWORD);

        long id = createArticle(user1Token, "受保護文章", "內容", List.of(), ArticleStatus.PUBLISHED);

        mockMvc.perform(delete("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(user2Token)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/articles/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/articles/" + id))
                .andExpect(status().isUnauthorized());
    }

    // ==================== PATCH /api/articles/{id}/takedown ====================

    @Test
    @DisplayName("PATCH /api/articles/{id}/takedown [正向] ADMIN 下架已發佈文章並寫入 takedownAt")
    void takedownArticlePositive() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);

        long id = createArticle(user1Token, "待下架文章", "內容", List.of(), ArticleStatus.PUBLISHED);

        mockMvc.perform(patch("/api/articles/" + id + "/takedown")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("takedown"))
                .andExpect(jsonPath("$.takedownAt").isNotEmpty());
    }

    @Test
    @DisplayName("PATCH /api/articles/{id}/takedown [反向] 重複下架 400、下架草稿 400、USER 403、不存在 404、未登入 401")
    void takedownArticleNegativeCases() throws Exception {
        String adminToken = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String user1Token = loginAs(USER1_EMAIL, USER_PASSWORD);

        long draftId = createArticle(user1Token, "草稿不可下架", "內容", List.of(), ArticleStatus.DRAFT);
        long pubId = createArticle(user1Token, "已發佈文章", "內容", List.of(), ArticleStatus.PUBLISHED);

        // 下架草稿 -> 400
        mockMvc.perform(patch("/api/articles/" + draftId + "/takedown")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isBadRequest());

        // 首次下架成功，重複下架 -> 400
        mockMvc.perform(patch("/api/articles/" + pubId + "/takedown")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/articles/" + pubId + "/takedown")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isBadRequest());

        // USER 不可下架 -> 403
        mockMvc.perform(patch("/api/articles/" + pubId + "/takedown")
                        .header(HttpHeaders.AUTHORIZATION, bearer(user1Token)))
                .andExpect(status().isForbidden());

        // 不存在 ID -> 404
        mockMvc.perform(patch("/api/articles/999999/takedown")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isNotFound());

        // 未登入 -> 401
        mockMvc.perform(patch("/api/articles/" + pubId + "/takedown"))
                .andExpect(status().isUnauthorized());
    }
}
