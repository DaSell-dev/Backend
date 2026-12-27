package dev.dasell.user.client;

import dev.dasell.user.data.exception.KakaoAuthFailedException;
import dev.dasell.user.data.exception.KakaoUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * 카카오에 보내는 요청 모양을 공식 문서(https://developers.kakao.com/docs/ko/kakaologin/rest-api) 기준으로 확인한다.
 * 실제 카카오는 부르지 않는다. 응답은 문서의 예제 모양(성공 본문, 실패 시 error·error_description·error_code)을 줄인 것.
 */
class KakaoRestClientTest {
    static final String REDIRECT = "https://app.dasell.dev/oauth/kakao";

    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    KakaoRestClient client(String secret) {
        return new KakaoRestClient(new KakaoProperties("rest-key", secret, List.of(REDIRECT), null, null), builder);
    }

    @Test
    void 토큰_요청은_문서대로_form으로_보낸다() {
        KakaoRestClient client = client("sec");
        server.expect(requestTo("https://kauth.kakao.com/oauth/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Content-Type", "application/x-www-form-urlencoded;charset=utf-8"))
                .andExpect(content().formDataContains(java.util.Map.of(
                        "grant_type", "authorization_code",
                        "client_id", "rest-key",
                        "redirect_uri", REDIRECT,
                        "code", "abc",
                        "client_secret", "sec")))
                .andRespond(withSuccess("""
                        {"token_type":"bearer","access_token":"AT","expires_in":43199,
                         "refresh_token":"RT","refresh_token_expires_in":5184000,"scope":"profile_nickname"}""",
                        MediaType.APPLICATION_JSON));

        assertThat(client.exchangeToken("abc", REDIRECT)).isEqualTo("AT");
        server.verify();
    }

    @Test
    void 시크릿이_없으면_client_secret을_보내지_않는다() {
        KakaoRestClient client = client("");
        server.expect(requestTo("https://kauth.kakao.com/oauth/token"))
                .andExpect(request -> assertThat(((org.springframework.mock.http.client.MockClientHttpRequest) request)
                        .getBodyAsString()).doesNotContain("client_secret"))
                .andRespond(withSuccess("{\"access_token\":\"AT\"}", MediaType.APPLICATION_JSON));
        assertThat(client.exchangeToken("abc", REDIRECT)).isEqualTo("AT");
    }

    @Test
    void 사용자_정보는_Bearer로_읽고_닉네임과_사진을_꺼낸다() {
        KakaoRestClient client = client(null);
        server.expect(requestTo("https://kapi.kakao.com/v2/user/me?secure_resource=true"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer AT"))
                .andRespond(withSuccess("""
                        {"id":123456789,"connected_at":"2022-04-11T01:45:28Z",
                         "kakao_account":{"profile_nickname_needs_agreement":false,
                           "profile":{"nickname":"홍길동","thumbnail_image_url":"https://k/110.jpg",
                                      "profile_image_url":"https://k/640.jpg","is_default_image":false}}}""",
                        MediaType.APPLICATION_JSON));

        assertThat(client.getUser("AT")).isEqualTo(new KakaoUser(123456789L, "홍길동", "https://k/640.jpg"));
    }

    @Test
    void 프로필_동의가_없으면_닉네임은_null() {
        KakaoRestClient client = client(null);
        server.expect(requestTo("https://kapi.kakao.com/v2/user/me?secure_resource=true"))
                .andRespond(withSuccess("{\"id\":7,\"kakao_account\":{\"profile_needs_agreement\":true}}",
                        MediaType.APPLICATION_JSON));
        assertThat(client.getUser("AT")).isEqualTo(new KakaoUser(7L, null, null));
    }

    @Test
    void 카카오_4xx는_인증_실패() {
        KakaoRestClient client = client(null);
        server.expect(requestTo("https://kauth.kakao.com/oauth/token"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body("""
                        {"error":"invalid_token","error_description":"invalid","error_code":"KOE400"}"""));
        assertThatThrownBy(() -> client.exchangeToken("used", REDIRECT)).isInstanceOf(KakaoAuthFailedException.class);
    }

    @Test
    void 카카오_5xx는_장애() {
        KakaoRestClient client = client(null);
        server.expect(requestTo("https://kapi.kakao.com/v2/user/me?secure_resource=true")).andRespond(withServerError());
        assertThatThrownBy(() -> client.getUser("AT")).isInstanceOf(KakaoUnavailableException.class);
    }

    @Test
    void 키가_없으면_부르지_않고_장애로_본다() {
        KakaoRestClient client = new KakaoRestClient(new KakaoProperties("", null, List.of(), null, null), builder);
        assertThatThrownBy(() -> client.exchangeToken("abc", REDIRECT)).isInstanceOf(KakaoUnavailableException.class);
        server.verify();
    }
}
