package sevendwarfs.minty.minty.minutes.service;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 회의록 저장 시각을 한국 시간으로 정하는 시계입니다.
 */
@Configuration
public class MinutesClockConfig {

    private static final ZoneId KOREA_ZONE = ZoneId.of("Asia/Seoul");

    @Bean
    public Clock koreaClock() {
        return Clock.system(KOREA_ZONE);
    }
}
