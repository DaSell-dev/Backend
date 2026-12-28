package dev.dasell.user;

import dev.dasell.user.client.KakaoClient;
import dev.dasell.user.client.KakaoUser;
import dev.dasell.user.data.exception.KakaoAuthFailedException;
import dev.dasell.user.data.exception.KakaoUnavailableException;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 테스트용 가짜 카카오. 실제 카카오를 부르지 않는다.
 * 인가 코드 "ok:{회원번호}:{닉네임}"이면 성공, "bad"면 인증 실패(카카오 4xx), "down"이면 카카오 장애(5xx·시간 초과).
 */
public class FakeKakaoClient implements KakaoClient {
    public final AtomicInteger exchangeCalls = new AtomicInteger();

    @Override
    public String exchangeToken(String code, String redirectUri) {
        exchangeCalls.incrementAndGet();
        if (code.equals("down")) {
            throw new KakaoUnavailableException();
        }
        if (!code.startsWith("ok:")) {
            throw new KakaoAuthFailedException();
        }
        return "token:" + code.substring(3);
    }

    @Override
    public KakaoUser getUser(String accessToken) {
        String[] parts = accessToken.substring("token:".length()).split(":", 2);
        return new KakaoUser(Long.parseLong(parts[0]), parts.length > 1 ? parts[1] : null,
                "https://k.kakaocdn.net/" + parts[0] + ".jpg");
    }

    public static String code(long kakaoId, String nickname) {
        return "ok:" + kakaoId + ":" + nickname;
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class Config {
        @Bean
        @Primary
        FakeKakaoClient fakeKakaoClient() {
            return new FakeKakaoClient();
        }
    }
}
