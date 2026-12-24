package com.iscms.backend.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("!prod")
public class OpenApiConfig {

    public static final String BEARER_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI iscmsOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("ISCMS — Intelligent Supply Chain Management System API")
                        .version("1.0.0")
                        .description("""
                                REST API cho Hệ thống Quản lý Chuỗi cung ứng & Kho thông minh (ISCMS — UTE Software Engineering).
                                
                                **Xác thực**: Sử dụng JWT Bearer Token từ `POST /api/v1/auth/login`.
                                **Phân quyền**: RBAC 7 vai trò chuẩn hóa + phân vùng phạm vi kho (`user_warehouses`) + Maker-Checker.
                                """))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME_NAME))
                .components(new Components().addSecuritySchemes(
                        BEARER_SCHEME_NAME,
                        new SecurityScheme()
                                .name(BEARER_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Provide JWT access token obtained from /api/v1/auth/login")
                ));
    }
}
