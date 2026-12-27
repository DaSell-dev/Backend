package dev.dasell.user.client;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 카카오 앱 설정. 키는 환경변수로만 받는다 (KAKAO_REST_API_KEY, KAKAO_CLIENT_SECRET).
 * redirectUris는 카카오 앱에 등록한 리다이렉트 URI 중 이 서버가 받아 줄 것만 적는다. 목록에 없으면 토큰 교환을 하지 않는다.
 */
@ConfigurationProperties(prefix = "kakao")
public record KakaoProperties(
        String restApiKey,
        String clientSecret,
        List<String> redirectUris,
        String authBaseUrl,
        String apiBaseUrl) {

    public KakaoProperties {
        redirectUris = redirectUris == null ? List.of() : redirectUris.stream().filter(u -> !u.isBlank()).toList();
        authBaseUrl = authBaseUrl == null || authBaseUrl.isBlank() ? "https://kauth.kakao.com" : authBaseUrl;
        apiBaseUrl = apiBaseUrl == null || apiBaseUrl.isBlank() ? "https://kapi.kakao.com" : apiBaseUrl;
    }

    public boolean allowsRedirectUri(String redirectUri) {
        return redirectUris.contains(redirectUri);
    }
}
