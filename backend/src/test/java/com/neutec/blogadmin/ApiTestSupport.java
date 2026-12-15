package com.neutec.blogadmin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neutec.blogadmin.dto.request.ArticleRequest;
import com.neutec.blogadmin.dto.request.LoginRequest;
import com.neutec.blogadmin.entity.ArticleStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
abstract class ApiTestSupport {

    protected static final String ADMIN_EMAIL = "admin@blog.com";
    protected static final String ADMIN_PASSWORD = "Admin123!";
    protected static final String USER1_EMAIL = "user1@blog.com";
    protected static final String USER2_EMAIL = "user2@blog.com";
    protected static final String USER_PASSWORD = "User123!";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    protected String loginAs(String email, String password) throws Exception {
        LoginRequest req = new LoginRequest(email, password);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    protected String bearer(String token) {
        return "Bearer " + token;
    }

    protected long createArticle(
            String userToken,
            String title,
            String content,
            List<String> tags,
            ArticleStatus statusValue) throws Exception {

        ArticleRequest req = ArticleRequest.builder()
                .title(title)
                .content(content)
                .tags(tags)
                .status(statusValue)
                .build();

        MvcResult result = mockMvc.perform(post("/api/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
