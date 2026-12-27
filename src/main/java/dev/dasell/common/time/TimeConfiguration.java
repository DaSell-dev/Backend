package dev.dasell.common.time;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** 시각은 Clock으로만 읽는다. 테스트에서 고정 시각을 넣기 위해서다. 거래일 같은 날짜는 한국 날짜다. */
@Configuration
public class TimeConfiguration {
    public static final ZoneId KST = ZoneId.of("Asia/Seoul");

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
