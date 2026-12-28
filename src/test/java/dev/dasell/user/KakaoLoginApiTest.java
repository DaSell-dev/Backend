package dev.dasell.user;

import com.jayway.jsonpath.JsonPath;
import dev.dasell.IntegrationTest;
import dev.dasell.user.data.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(FakeKakaoClient.Config.class)
@TestPropertySource(properties = "kakao.redirect-uris=https://app.dasell.dev/oauth/kakao,http://localhost:5173/oauth/kakao")
class KakaoLoginApiTest extends IntegrationTest {
    static final String REDIRECT = "https://app.dasell.dev/oauth/kakao";

    @Autowired
    MockMvc mvc;
    @Autowired
    UserRepository userRepository;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    FakeKakaoClient kakao;

    long kakaoId = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);

    ResultActions login(String code, String redirectUri) throws Exception {
        String body = "{\"code\":\"%s\",\"redirectUri\":\"%s\"}".formatted(code, redirectUri);
        return mvc.perform(post("/api/v1/auth/kakao").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void 처음이면_가입하고_토큰을_준다() throws Exception {
        String res = login(FakeKakaoClient.code(kakaoId, "영희"), REDIRECT)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        var user = userRepository.findByKakaoId(kakaoId).orElseThrow();
        assertThat(user.getNickname()).isEqualTo("영희");
        assertThat(user.getProfileImageUrl()).isEqualTo("https://k.kakaocdn.net/" + kakaoId + ".jpg");

        // 받은 access token으로 인증이 통과한다 (없는 경로라 404)
        String accessToken = JsonPath.read(res, "$.data.accessToken");
        mvc.perform(get("/api/v1/none").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void 두_번째_로그인은_가입하지_않고_같은_회원() throws Exception {
        login(FakeKakaoClient.code(kakaoId, "영희"), REDIRECT).andExpect(status().isOk());
        Long firstId = userRepository.findByKakaoId(kakaoId).orElseThrow().getId();

        login(FakeKakaoClient.code(kakaoId, "영희2"), "http://localhost:5173/oauth/kakao").andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE kakao_id = ?", Long.class, kakaoId))
                .isEqualTo(1);
        assertThat(userRepository.findByKakaoId(kakaoId).orElseThrow().getId()).isEqualTo(firstId);
    }

    @Test
    void 닉네임_동의가_없으면_기본_닉네임() throws Exception {
        login("ok:" + kakaoId, REDIRECT).andExpect(status().isOk());
        assertThat(userRepository.findByKakaoId(kakaoId).orElseThrow().getNickname()).isEqualTo("다셀 이웃");
    }

    @Test
    void 허용_목록에_없는_리다이렉트_URI는_카카오를_부르지_않고_400() throws Exception {
        int before = kakao.exchangeCalls.get();
        login(FakeKakaoClient.code(kakaoId, "영희"), "https://evil.example.com/oauth/kakao")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("U4002"));
        assertThat(kakao.exchangeCalls.get()).isEqualTo(before);
        assertThat(userRepository.findByKakaoId(kakaoId)).isEmpty();
    }

    @Test
    void 카카오가_인가_코드를_거절하면_401() throws Exception {
        login("bad", REDIRECT).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("U4011"));
    }

    @Test
    void 카카오_장애면_502() throws Exception {
        login("down", REDIRECT).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error.code").value("C502"));
    }

    @Test
    void 인가_코드가_비면_400() throws Exception {
        login("", REDIRECT).andExpect(status().isBadRequest());
    }
}
