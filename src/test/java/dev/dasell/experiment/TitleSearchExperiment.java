package dev.dasell.experiment;

import dev.dasell.IntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 매물 제목 검색: 인덱스 없는 ILIKE와 pg_trgm GIN 인덱스를 같은 데이터, 같은 쿼리로 잰다.
 * 서울 안 30km 네모에 매물 10만 개, 앱과 같은 조건(반경, 삭제 안 됨, 최신순 20개)으로 찾는다.
 * 실제 스키마를 건드리지 않게 실험용 테이블(exp_title_listing)을 쓴다.
 */
@Tag("experiment")
class TitleSearchExperiment extends IntegrationTest {
    private static final int ROWS = 100_000;
    private static final int RUNS = 200;
    // 서울시청
    private static final double LNG = 126.9780, LAT = 37.5665;

    /** 검색어별 성격: 3글자 이상(인덱스가 잘 듣는 경우), 2글자(trigram을 못 뽑는 경우), 흔한 단어 */
    private static final List<String[]> KEYWORDS = List.of(
            new String[]{"레오폴드", "3글자 이상, 드묾"},
            new String[]{"아이패드", "3글자 이상, 흔함"},
            new String[]{"의자", "2글자"},
            new String[]{"mx", "영문 2글자"});

    private static final String QUERY = """
            SELECT id, title, price FROM exp_title_listing
            WHERE deleted_at IS NULL
              AND ST_DWithin(location, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?)
              AND title ILIKE ? ESCAPE '!'
            ORDER BY id DESC LIMIT 20""";

    /** 2글자 이하 우회: 식으로 감싸 계획기가 trigram 인덱스를 못 쓰게 한다 (ListingConditions.titleContains와 같은 방식) */
    private static final String QUERY_SHORT = QUERY.replace("AND title ILIKE", "AND (title || '') ILIKE");

    @Autowired
    JdbcTemplate jdbc;

    private final StringBuilder plans = new StringBuilder();

    @Test
    void 제목_검색_인덱스_전후() throws Exception {
        jdbc.execute("DROP TABLE IF EXISTS exp_title_listing");
        jdbc.execute("""
                CREATE TABLE exp_title_listing (
                    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                    title VARCHAR(100) NOT NULL,
                    price BIGINT NOT NULL,
                    location geography(Point, 4326) NOT NULL,
                    deleted_at TIMESTAMPTZ)""");
        // 제목 = 물건 17종 중 하나 + 상태 + 일련번호. '레오폴드'는 17종 중 1종(약 6%), '아이패드' 2종(약 12%), '의자' 3종(약 18%)
        jdbc.update("""
                INSERT INTO exp_title_listing (title, price, location, deleted_at)
                SELECT (ARRAY['아이패드 미니 6','아이패드 에어','갤럭시 탭 S9','맥북 에어 M2','캠핑 의자','사무용 의자','식탁 의자 2개',
                              '로지텍 MX Master 3S','로지텍 MX Keys','무인양품 선반','이케아 포엥','닌텐도 스위치','에어팟 프로',
                              '다이슨 청소기','전기 자전거','유모차','레오폴드 FC750R'])[1 + (abs(hashtext(g::text)) %% 17)]
                       || ' ' || (ARRAY['미개봉','거의 새것','사용감 있음','급처'])[1 + (g %% 4)] || ' ' || g,
                       1000 + (g %% 500) * 1000,
                       ST_SetSRID(ST_MakePoint(%f + (random() - 0.5) * 0.34, %f + (random() - 0.5) * 0.27), 4326)::geography,
                       CASE WHEN g %% 20 = 0 THEN now() END
                FROM generate_series(1, %d) g""".formatted(LNG, LAT, ROWS));
        jdbc.execute("CREATE INDEX ON exp_title_listing USING GIST (location)");
        jdbc.execute("ANALYZE exp_title_listing");

        StringBuilder out = new StringBuilder("rows=%d runs=%d radius=3km,10km limit=20%n".formatted(ROWS, RUNS));
        out.append("검색어 | 성격 | 반경 | 인덱스 없음 p50/p95(ms) | trigram GIN p50/p95(ms) | GIN + 2글자 이하 우회 p50/p95(ms) | 결과 수 | GIN 계획 | 우회 계획\n");

        List<double[]> before = new ArrayList<>();
        for (String[] k : KEYWORDS) {
            for (int radius : new int[]{3_000, 10_000}) {
                before.add(measure(QUERY, k[0], radius));
            }
        }
        jdbc.execute("CREATE INDEX exp_title_trgm ON exp_title_listing USING GIN (title gin_trgm_ops)");
        jdbc.execute("VACUUM ANALYZE exp_title_listing");

        int i = 0;
        for (String[] k : KEYWORDS) {
            for (int radius : new int[]{3_000, 10_000}) {
                double[] b = before.get(i++);
                double[] a = measure(QUERY, k[0], radius);
                String shortQuery = k[0].codePointCount(0, k[0].length()) < 3 ? QUERY_SHORT : QUERY;
                double[] c = measure(shortQuery, k[0], radius);
                out.append("%s | %s | %dkm | %.2f / %.2f | %.2f / %.2f | %.2f / %.2f | %d | %s | %s%n".formatted(
                        k[0], k[1], radius / 1000, b[0], b[1], a[0], a[1], c[0], c[1], count(k[0], radius),
                        planOf(QUERY, k[0], radius), planOf(shortQuery, k[0], radius)));
            }
        }
        Path file = Path.of("build/experiments/title-search.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, out);
        Files.writeString(Path.of("build/experiments/title-search-plans.txt"), plans);
        System.out.println(out);
        jdbc.execute("DROP TABLE exp_title_listing");
    }

    /** 워밍업 20회 뒤 RUNS회 잰다. [p50, p95] */
    double[] measure(String query, String keyword, int radius) {
        for (int w = 0; w < 20; w++) {
            run(query, keyword, radius);
        }
        List<Double> ms = new ArrayList<>();
        for (int r = 0; r < RUNS; r++) {
            long t = System.nanoTime();
            run(query, keyword, radius);
            ms.add((System.nanoTime() - t) / 1_000_000.0);
        }
        Collections.sort(ms);
        return new double[]{ms.get(RUNS / 2), ms.get((int) (RUNS * 0.95))};
    }

    void run(String query, String keyword, int radius) {
        jdbc.queryForList(query, LNG, LAT, (double) radius, "%" + keyword + "%");
    }

    int count(String keyword, int radius) {
        return jdbc.queryForList(QUERY, LNG, LAT, (double) radius, "%" + keyword + "%").size();
    }

    /** 실행 계획에서 어떤 인덱스를 탔는지만 뽑는다 */
    String planOf(String query, String keyword, int radius) {
        String sql = query.replaceFirst("\\?", String.valueOf(LNG)).replaceFirst("\\?", String.valueOf(LAT))
                .replaceFirst("\\?", String.valueOf((double) radius)).replaceFirst("\\?", "'%" + keyword + "%'");
        String plan = String.join(" ", jdbc.queryForList("EXPLAIN " + sql, String.class));
        plans.append("## ").append(keyword).append(' ').append(radius).append('\n').append(sql).append('\n')
                .append(String.join("\n", jdbc.queryForList("EXPLAIN " + sql, String.class))).append("\n\n");
        List<String> used = new ArrayList<>();
        if (plan.contains("exp_title_trgm")) used.add("trgm");
        if (plan.contains("location_idx")) used.add("gist");
        if (plan.contains("exp_title_listing_pkey")) used.add("pk");
        if (plan.contains("Seq Scan")) used.add("seq");
        return String.join("+", used);
    }
}
