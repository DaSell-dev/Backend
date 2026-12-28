package dev.dasell.experiment;

import dev.dasell.IntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 같은 카카오 회원의 첫 로그인이 동시에 20개 들어올 때 가입 방식별로 회원이 몇 명 생기고 몇 건이 실패하는지 잰다.
 * 카카오 호출은 빼고 회원 조회·가입 트랜잭션만 잰다 (실제 코드에서도 카카오 호출은 트랜잭션 밖).
 * - 조회 후 저장 (UNIQUE 없음): 중복 가입이 생기는지
 * - 조회 후 저장 + UNIQUE: 중복은 DB가 막지만 진 요청이 에러(로그인 실패)가 되는지
 * - INSERT ON CONFLICT DO NOTHING + 재조회 (선택, UserRepository.insertIfAbsent와 같은 SQL)
 */
@Tag("experiment")
@TestPropertySource(properties = "spring.datasource.hikari.maximum-pool-size=30")
class KakaoSignupExperiment extends IntegrationTest {
    private static final int ROUNDS = 50;
    private static final int REQUESTS = 20;

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    TransactionTemplate tx;

    interface Signup {
        long run(String table, long kakaoId);
    }

    record Result(String name, int duplicatedRounds, long extraUsers, int failedRequests, double p50, double p95) {
    }

    @Test
    void 가입_방식_비교() throws Exception {
        jdbc.execute("DROP TABLE IF EXISTS exp_user_plain, exp_user_unique");
        jdbc.execute("CREATE TABLE exp_user_plain (id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, kakao_id BIGINT NOT NULL, nickname VARCHAR(50) NOT NULL)");
        jdbc.execute("CREATE TABLE exp_user_unique (id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, kakao_id BIGINT NOT NULL UNIQUE, nickname VARCHAR(50) NOT NULL)");

        measure("워밍업", "exp_user_unique", 0, this::upsert);
        Result naive = measure("조회 후 저장 (UNIQUE 없음)", "exp_user_plain", 1_000_000, this::readThenInsert);
        Result unique = measure("조회 후 저장 + UNIQUE", "exp_user_unique", 2_000_000, this::readThenInsert);
        Result upsert = measure("INSERT ON CONFLICT + 재조회", "exp_user_unique", 3_000_000, this::upsert);

        StringBuilder out = new StringBuilder("rounds=%d requests=%d threads=%d pool=30%n".formatted(ROUNDS, REQUESTS, REQUESTS));
        out.append("방식 | 중복 가입된 회원 | 초과 가입 | 실패한 요청 | 요청 p50(ms) | 요청 p95(ms)\n");
        for (Result r : List.of(naive, unique, upsert)) {
            out.append("%s | %d/%d | %d | %d/%d | %.2f | %.2f%n".formatted(r.name, r.duplicatedRounds, ROUNDS,
                    r.extraUsers, r.failedRequests, ROUNDS * REQUESTS, r.p50, r.p95));
        }
        Path file = Path.of("build/experiments/kakao-signup.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, out);
        System.out.println(out);
        jdbc.execute("DROP TABLE exp_user_plain, exp_user_unique");

        assertThat(upsert.extraUsers).isZero();
        assertThat(upsert.failedRequests).isZero();
    }

    /** 단순 구현: 조회해서 없으면 저장 */
    private long readThenInsert(String table, long kakaoId) {
        return tx.execute(s -> {
            List<Long> found = jdbc.queryForList("SELECT id FROM " + table + " WHERE kakao_id = ?", Long.class, kakaoId);
            if (!found.isEmpty()) {
                return found.getFirst();
            }
            return jdbc.queryForObject("INSERT INTO " + table + " (kakao_id, nickname) VALUES (?, '동시') RETURNING id",
                    Long.class, kakaoId);
        });
    }

    /** 고친 구현: 조회해서 없으면 ON CONFLICT DO NOTHING으로 넣고 다시 조회 (UserService.findOrCreateByKakao) */
    private long upsert(String table, long kakaoId) {
        return tx.execute(s -> {
            List<Long> found = jdbc.queryForList("SELECT id FROM " + table + " WHERE kakao_id = ?", Long.class, kakaoId);
            if (!found.isEmpty()) {
                return found.getFirst();
            }
            jdbc.update("INSERT INTO " + table + " (kakao_id, nickname) VALUES (?, '동시') ON CONFLICT (kakao_id) DO NOTHING", kakaoId);
            return jdbc.queryForObject("SELECT id FROM " + table + " WHERE kakao_id = ?", Long.class, kakaoId);
        });
    }

    private Result measure(String name, String table, long baseKakaoId, Signup signup) throws Exception {
        int duplicated = 0;
        long extra = 0;
        int failed = 0;
        List<Double> ms = Collections.synchronizedList(new ArrayList<>());
        try (ExecutorService pool = Executors.newFixedThreadPool(REQUESTS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long kakaoId = baseKakaoId + round;
                CountDownLatch ready = new CountDownLatch(REQUESTS);
                CountDownLatch start = new CountDownLatch(1);
                List<Future<Boolean>> futures = new ArrayList<>();
                for (int i = 0; i < REQUESTS; i++) {
                    futures.add(pool.submit(() -> {
                        ready.countDown();
                        start.await();
                        long t = System.nanoTime();
                        try {
                            signup.run(table, kakaoId);
                            return true;
                        } catch (DataIntegrityViolationException e) {
                            return false; // UNIQUE 위반: 실제 API라면 500, 로그인 실패
                        } finally {
                            ms.add((System.nanoTime() - t) / 1_000_000.0);
                        }
                    }));
                }
                ready.await();
                start.countDown();
                for (Future<Boolean> f : futures) {
                    if (!f.get()) {
                        failed++;
                    }
                }
                long users = jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE kakao_id = ?", Long.class, kakaoId);
                if (users > 1) {
                    duplicated++;
                    extra += users - 1;
                }
            }
        }
        List<Double> sorted = new ArrayList<>(ms);
        Collections.sort(sorted);
        double p50 = sorted.isEmpty() ? 0 : sorted.get(sorted.size() / 2);
        double p95 = sorted.isEmpty() ? 0 : sorted.get((int) (sorted.size() * 0.95));
        return new Result(name, duplicated, extra, failed, p50, p95);
    }
}
