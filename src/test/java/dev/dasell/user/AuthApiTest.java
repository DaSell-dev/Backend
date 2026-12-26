package dev.dasell.user;

import dev.dasell.IntegrationTest;
import dev.dasell.user.data.dto.response.TokenResponseDto;
import dev.dasell.user.data.entity.User;
import dev.dasell.user.data.repository.UserRepository;
import dev.dasell.user.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.ThreadLocalRandom;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthApiTest extends IntegrationTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    UserRepository userRepository;
    @Autowired
    AuthService authService;

    TokenResponseDto token;

    @BeforeEach
    void setUp() {
        User user = userRepository.save(User.builder()
                .kakaoId(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)).nickname("철수").build());
        token = authService.issueToken(user);
    }

    @Test
    void 토큰이_없으면_401() throws Exception {
        mvc.perform(get("/api/v1/none")).andExpect(status().isUnauthorized());
    }

    @Test
    void access_token은_인증을_통과한다() throws Exception {
        mvc.perform(get("/api/v1/none").header("Authorization", "Bearer " + token.accessToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void refresh_token으로는_API를_부를_수_없다() throws Exception {
        mvc.perform(get("/api/v1/none").header("Authorization", "Bearer " + token.refreshToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 일반_회원은_관리자_API를_부를_수_없다() throws Exception {
        mvc.perform(get("/api/v1/admin/none").header("Authorization", "Bearer " + token.accessToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    void 재발급하면_예전_refresh_token은_못_쓴다() throws Exception {
        String body = "{\"refreshToken\":\"" + token.refreshToken() + "\"}";
        mvc.perform(post("/api/v1/auth/reissue").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/reissue").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 로그아웃한_access_token은_못_쓴다() throws Exception {
        String bearer = "Bearer " + token.accessToken();
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", bearer)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/none").header("Authorization", bearer)).andExpect(status().isUnauthorized());
    }

    @Test
    void 깨진_JSON은_400() throws Exception {
        mvc.perform(post("/api/v1/auth/reissue").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
    }
}
