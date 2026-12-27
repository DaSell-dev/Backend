package dev.dasell.user.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import dev.dasell.user.data.exception.KakaoAuthFailedException;
import dev.dasell.user.data.exception.KakaoUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;

/**
 * 카카오 로그인 REST API 구현. 사양: https://developers.kakao.com/docs/ko/kakaologin/rest-api (2026-12-28 확인)
 * - 토큰 받기: POST {kauth}/oauth/token, form(grant_type=authorization_code, client_id, redirect_uri, code, client_secret)
 * - 사용자 정보: GET {kapi}/v2/user/me, Authorization: Bearer {access_token}
 */
@Slf4j
public class KakaoRestClient implements KakaoClient {
    private static final MediaType FORM_UTF8 = MediaType.valueOf("application/x-www-form-urlencoded;charset=utf-8");

    private final KakaoProperties properties;
    private final RestClient restClient;

    public KakaoRestClient(KakaoProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.restClient = builder
                .defaultStatusHandler(HttpStatusCode::is4xxClientError, (request, response) -> {
                    // 본문은 {error, error_description, error_code(KOE...)}. 비밀값은 들어 있지 않다
                    log.warn("[kakao] {} {} -> {} {}", request.getMethod(), request.getURI().getPath(),
                            response.getStatusCode().value(),
                            StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8));
                    throw new KakaoAuthFailedException();
                })
                .defaultStatusHandler(HttpStatusCode::is5xxServerError, (request, response) -> {
                    log.error("[kakao] {} {} -> {}", request.getMethod(), request.getURI().getPath(),
                            response.getStatusCode().value());
                    throw new KakaoUnavailableException();
                })
                .build();
    }

    @Override
    public String exchangeToken(String code, String redirectUri) {
        if (properties.restApiKey() == null || properties.restApiKey().isBlank()) {
            log.error("[kakao] KAKAO_REST_API_KEY가 설정되지 않았습니다");
            throw new KakaoUnavailableException();
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", properties.restApiKey());
        form.add("redirect_uri", redirectUri);
        form.add("code", code);
        // 클라이언트 시크릿을 켠 앱이면 필수, 끈 앱이면 보내지 않는다
        if (properties.clientSecret() != null && !properties.clientSecret().isBlank()) {
            form.add("client_secret", properties.clientSecret());
        }
        TokenResponse token = call(() -> restClient.post()
                .uri(properties.authBaseUrl() + "/oauth/token")
                .contentType(FORM_UTF8)
                .body(form)
                .retrieve()
                .body(TokenResponse.class));
        if (token == null || token.accessToken() == null) {
            throw new KakaoAuthFailedException();
        }
        return token.accessToken();
    }

    @Override
    public KakaoUser getUser(String accessToken) {
        UserResponse user = call(() -> restClient.get()
                .uri(properties.apiBaseUrl() + "/v2/user/me?secure_resource=true")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .header(HttpHeaders.CONTENT_TYPE, FORM_UTF8.toString())
                .retrieve()
                .body(UserResponse.class));
        if (user == null || user.id() == null) {
            throw new KakaoAuthFailedException();
        }
        UserResponse.Profile profile = user.kakaoAccount() == null ? null : user.kakaoAccount().profile();
        return new KakaoUser(user.id(),
                profile == null ? null : profile.nickname(),
                profile == null ? null : profile.profileImageUrl());
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (ResourceAccessException e) {
            log.error("[kakao] 연결 실패 또는 시간 초과: {}", e.getMessage());
            throw new KakaoUnavailableException();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenResponse(@JsonProperty("access_token") String accessToken) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record UserResponse(Long id, @JsonProperty("kakao_account") Account kakaoAccount) {
        @JsonIgnoreProperties(ignoreUnknown = true)
        record Account(Profile profile) {
        }

        @JsonIgnoreProperties(ignoreUnknown = true)
        record Profile(String nickname, @JsonProperty("profile_image_url") String profileImageUrl) {
        }
    }
}
