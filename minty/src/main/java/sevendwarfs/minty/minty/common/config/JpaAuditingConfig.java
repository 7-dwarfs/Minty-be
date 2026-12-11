package sevendwarfs.minty.minty.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * BaseTimeEntity의 생성·수정 시각을 채우도록 JPA Auditing을 켭니다.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
