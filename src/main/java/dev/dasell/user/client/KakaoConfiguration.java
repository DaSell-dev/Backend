package dev.dasell.user.client;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
@EnableConfigurationProperties(KakaoProperties.class)
public class KakaoConfiguration {
    @Bean
    KakaoClient kakaoClient(KakaoProperties properties) {
        // 카카오가 느려도 요청 스레드가 오래 묶이지 않게 시간 제한을 둔다
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return new KakaoRestClient(properties, RestClient.builder().requestFactory(factory));
    }
}
