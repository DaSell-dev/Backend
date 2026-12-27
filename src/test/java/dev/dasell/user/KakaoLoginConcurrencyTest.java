package dev.dasell.user;

import dev.dasell.IntegrationTest;
import dev.dasell.user.data.dto.request.KakaoLoginRequestDto;
import dev.dasell.user.service.KakaoLoginService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;

/** 같은 사람의 첫 로그인이 동시에 여러 번 들어와도 회원은 한 명만 생기고, 모든 요청이 성공한다. */
@Import(FakeKakaoClient.Config.class)
@TestPropertySource(properties = "kakao.redirect-uris=https://app.dasell.dev/oauth/kakao,http://localhost:5173/oauth/kakao")
class KakaoLoginConcurrencyTest extends IntegrationTest {
    static final int THREADS = 20;
    static final int ROUNDS = 5;

    @Autowired
    KakaoLoginService kakaoLoginService;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void 동시_첫_로그인_20개에도_회원은_1명() throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(THREADS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long kakaoId = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
                var request = new KakaoLoginRequestDto(FakeKakaoClient.code(kakaoId, "동시"),
                        KakaoLoginApiTest.REDIRECT);
                CountDownLatch start = new CountDownLatch(1);
                List<Future<?>> futures = new ArrayList<>();
                for (int i = 0; i < THREADS; i++) {
                    futures.add(pool.submit(() -> {
                        start.await();
                        return kakaoLoginService.login(request);
                    }));
                }
                start.countDown();
                for (Future<?> f : futures) {
                    f.get(); // 하나라도 예외면 여기서 실패
                }
                assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE kakao_id = ?", Long.class, kakaoId))
                        .isEqualTo(1);
            }
        }
    }
}
