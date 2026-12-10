package sevendwarfs.minty.minty.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI(Swagger UI)와 JWT Bearer 인증 설정을 관리합니다.
 */
@Configuration
public class SwaggerConfig {
    @Bean
    public OpenAPI openAPI() {
        SecurityScheme bearerSecurityScheme = new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description("로그인 응답에서 발급받은 accessToken을 입력해 주세요. (Bearer 접두사는 자동으로 추가됩니다.)");

        return new OpenAPI()
                .components(new Components().addSecuritySchemes("bearerAuth", bearerSecurityScheme))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .info(apiInfo());
    }

    private Info apiInfo() {
        return new Info()
                .title("Minty API")
                .description("Minty — AI 회의록 서비스 백엔드 API 명세서")
                .version("1.0.0");
    }
}
