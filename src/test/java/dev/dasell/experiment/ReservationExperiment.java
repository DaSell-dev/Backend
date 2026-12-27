package dev.dasell.experiment;

import dev.dasell.IntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 한 매물에 들어온 제안 100개를 동시에 수락할 때 예약 방식별로 몇 건이 성공하는지 잰다.
 * DB 제약이 결과를 가리지 않도록 제약이 없는 실험용 테이블을 쓴다.
 */
@Tag("experiment")
@TestPropertySource(properties = "spring.datasource.hikari.maximum-pool-size=50")
class ReservationExperiment extends IntegrationTest {
    private static final int ROUNDS = 50;
    private static final int REQUESTS = 100;

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    TransactionTemplate tx;

    interface Reserve {
        boolean run(long listingId, long buyerId);
    }

    @Test
    void 예약_방식_비교() throws Exception {
        jdbc.execute("CREATE TABLE exp_listing (id BIGINT PRIMARY KEY, status VARCHAR(20) NOT NULL, buyer_id BIGINT)");
        jdbc.execute("CREATE TABLE exp_reservation (listing_id BIGINT NOT NULL, buyer_id BIGINT NOT NULL)");

        measure("워밍업", 0, this::conditionalUpdate);
        Result naive = measure("조회 후 수정", 1_000, this::readThenWrite);
        Result lock = measure("비관적 락", 2_000, this::pessimisticLock);
        Result conditional = measure("조건부 UPDATE", 3_000, this::conditionalUpdate);

        StringBuilder out = new StringBuilder("rounds=%d requests=%d threads=%d pool=50%n"
                .formatted(ROUNDS, REQUESTS, REQUESTS));
        out.append("방식 | 중복 예약된 매물 | 초과 예약 건수 | 요청 p50(ms) | 요청 p95(ms)\n");
        for (Result r : List.of(naive, lock, conditional)) {
            out.append("%s | %d/%d | %d | %.1f | %.1f%n".formatted(
                    r.name, r.brokenListings, ROUNDS, r.extra, r.p50, r.p95));
        }
        Path file = Path.of("build/experiments/reservation.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, out);

        assertThat(lock.extra).isZero();
        assertThat(conditional.extra).isZero();
    }

    private boolean readThenWrite(long listing, long buyer) {
        String status = jdbc.queryForObject("SELECT status FROM exp_listing WHERE id = ?", String.class, listing);
        if (!"ON_SALE".equals(status)) {
            return false;
        }
        jdbc.update("UPDATE exp_listing SET status = 'RESERVED', buyer_id = ? WHERE id = ?", buyer, listing);
        return record(listing, buyer);
    }

    private boolean pessimisticLock(long listing, long buyer) {
        String status = jdbc.queryForObject("SELECT status FROM exp_listing WHERE id = ? FOR UPDATE",
                String.class, listing);
        if (!"ON_SALE".equals(status)) {
            return false;
        }
        jdbc.update("UPDATE exp_listing SET status = 'RESERVED', buyer_id = ? WHERE id = ?", buyer, listing);
        return record(listing, buyer);
    }

    private boolean conditionalUpdate(long listing, long buyer) {
        int updated = jdbc.update(
                "UPDATE exp_listing SET status = 'RESERVED', buyer_id = ? WHERE id = ? AND status = 'ON_SALE'",
                buyer, listing);
        return updated == 1 && record(listing, buyer);
    }

    private boolean record(long listing, long buyer) {
        return jdbc.update("INSERT INTO exp_reservation VALUES (?, ?)", listing, buyer) == 1;
    }

    private Result measure(String name, long base, Reserve reserve) throws Exception {
        List<Double> times = Collections.synchronizedList(new ArrayList<>());
        try (var pool = Executors.newFixedThreadPool(REQUESTS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                long listing = base + round;
                jdbc.update("INSERT INTO exp_listing VALUES (?, 'ON_SALE', NULL)", listing);
                CountDownLatch ready = new CountDownLatch(REQUESTS);
                CountDownLatch start = new CountDownLatch(1);
                List<Future<?>> futures = new ArrayList<>();
                for (int i = 0; i < REQUESTS; i++) {
                    long buyer = i;
                    futures.add(pool.submit(() -> {
                        ready.countDown();
                        start.await();
                        long begin = System.nanoTime();
                        tx.execute(s -> reserve.run(listing, buyer));
                        times.add((System.nanoTime() - begin) / 1e6);
                        return null;
                    }));
                }
                ready.await();
                start.countDown();
                for (Future<?> f : futures) {
                    f.get();
                }
            }
        }
        List<Integer> counts = jdbc.queryForList(
                "SELECT count(*)::int FROM exp_reservation WHERE listing_id > ? AND listing_id <= ? GROUP BY listing_id",
                Integer.class, base, base + ROUNDS);
        assertThat(counts).hasSize(ROUNDS);
        List<Double> sorted = times.stream().sorted().toList();
        return new Result(name, (int) counts.stream().filter(c -> c > 1).count(),
                counts.stream().mapToInt(c -> c - 1).sum(),
                sorted.get(sorted.size() / 2), sorted.get((int) (sorted.size() * 0.95)));
    }

    record Result(String name, int brokenListings, int extra, double p50, double p95) {
    }
}
