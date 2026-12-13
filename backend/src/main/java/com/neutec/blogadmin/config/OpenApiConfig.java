package com.neutec.blogadmin.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI blogAdminOpenAPI() {
        SecurityScheme bearerScheme = new SecurityScheme()
                .name("BearerAuth")
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description("請輸入登入後取得的 JWT（無須加上 Bearer 前綴）");

        return new OpenAPI()
                .info(new Info()
                        .title("Blog Admin System API")
                        .version("1.0.0")
                        .description("部落格後台管理系統 RESTful API（整合 Spring Security、JWT + Caffeine 30 分鐘滑動過期與 @Role 權限控管）"))
                .components(new Components().addSecuritySchemes("BearerAuth", bearerScheme));
    }
}
