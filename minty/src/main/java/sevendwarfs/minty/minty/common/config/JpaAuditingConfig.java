package sevendwarfs.minty.minty.common.config;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "koreaDateTimeProvider")
public class JpaAuditingConfig {

    private static final ZoneId KOREA_ZONE = ZoneId.of("Asia/Seoul");

    @Bean
    public DateTimeProvider koreaDateTimeProvider() {
        return () -> Optional.of(LocalDateTime.now(KOREA_ZONE));
    }
}

