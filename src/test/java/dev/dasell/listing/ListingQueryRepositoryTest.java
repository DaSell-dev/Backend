package dev.dasell.listing;

import dev.dasell.IntegrationTest;
import dev.dasell.listing.data.entity.Listing;
import dev.dasell.listing.data.enums.ListingStatus;
import dev.dasell.listing.data.repository.ListingQueryRepository;
import dev.dasell.listing.data.repository.ListingSearchCondition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * QueryDSL 매물 조회. 다른 테스트의 매물(역삼동)과 섞이지 않게 제주에 새 카테고리로 만든다.
 * 제주 기준점: 126.5312, 33.4996
 */
@TestPropertySource(properties =
        "spring.jpa.properties.hibernate.session_factory.statement_inspector=dev.dasell.listing.SqlCapture")
class ListingQueryRepositoryTest extends IntegrationTest {
    static final double LNG = 126.5312, LAT = 33.4996;

    @Autowired
    ListingQueryRepository repository;
    @Autowired
    JdbcTemplate jdbc;

    long seller;
    long category;
    long near1, near2, nearSold, nearDeleted, far;

    @BeforeEach
    void setUp() {
        seller = user();
        category = jdbc.queryForObject("INSERT INTO category (name) VALUES (?) RETURNING id", Long.class,
                "t-" + UUID.randomUUID().toString().substring(0, 8));
        // 기준점에서 약 0.5km, 1km, 1km(판매완료), 1km(삭제), 약 20km
        near1 = listing(10_000, 126.5360, 33.4996, "ON_SALE", false);
        near2 = listing(30_000, 126.5420, 33.4996, "ON_SALE", false);
        nearSold = listing(20_000, 126.5420, 33.4990, "SOLD", false);
        nearDeleted = listing(20_000, 126.5400, 33.4990, "ON_SALE", true);
        far = listing(20_000, 126.7500, 33.4996, "ON_SALE", false);
    }

    @Test
    void 반경_카테고리_상태_삭제를_한번에_건다() {
        List<Long> ids = ids(repository.search(cond(3_000, null, null, Set.of(ListingStatus.ON_SALE), null)));
        assertThat(ids).containsExactly(near2, near1);
    }

    @Test
    void 값이_없는_조건은_빠진다() {
        List<Long> ids = ids(repository.search(new ListingSearchCondition(
                null, null, null, category, null, null, null, null, null, 20)));
        assertThat(ids).containsExactly(far, nearSold, near2, near1);
    }

    @Test
    void 가격_범위() {
        List<Long> ids = ids(repository.search(cond(50_000, 15_000L, 25_000L, null, null)));
        assertThat(ids).containsExactly(far, nearSold);
    }

    @Test
    void 커서로_다음_페이지() {
        List<Long> first = ids(repository.search(cond(50_000, null, null, null, null, 2)));
        List<Long> next = ids(repository.search(cond(50_000, null, null, null, first.get(1), 2)));
        assertThat(first).containsExactly(far, nearSold);
        assertThat(next).containsExactly(near2, near1);
    }

    @Test
    void 내_판매_목록도_같은_조건을_쓴다() {
        List<Long> ids = ids(repository.findBySeller(seller, Set.of(ListingStatus.SOLD), null, 20));
        assertThat(ids).containsExactly(nearSold);
    }

    @Test
    void 반경_검색은_GIST_인덱스를_탄다() {
        // 인덱스를 고를 만큼 매물을 깔아 둔다 (한국 전역에 2만 개)
        jdbc.update("""
                INSERT INTO listing (seller_id, category_id, title, description, price, sale_type, region_name, location)
                SELECT ?, ?, '더미', '설명', 1000 + (g % 100) * 1000, 'FIXED', '어딘가',
                       ST_SetSRID(ST_MakePoint(126 + random() * 3, 34 + random() * 4), 4326)::geography
                FROM generate_series(1, 20000) g""", seller, category);
        jdbc.execute("ANALYZE listing");

        SqlCapture.SQL.clear();
        repository.search(new ListingSearchCondition(LNG, LAT, 3_000, null, null, null, null, null, null, 20));
        String sql = SqlCapture.SQL.stream().filter(s -> s.contains("listing")).reduce((a, b) -> b).orElseThrow();

        // 바인딩 순서: 경도, 위도, 반경, limit
        Object[] params = {LNG, LAT, 3_000.0, 20};
        assertThat(sql.chars().filter(ch -> ch == '?').count()).isEqualTo(params.length);
        String literal = sql;
        for (Object p : params) {
            literal = literal.replaceFirst("\\?", p.toString());
        }
        String plan = String.join("\n", jdbc.queryForList("EXPLAIN " + literal, String.class));
        System.out.println("SQL: " + sql + "\nPLAN:\n" + plan);
        assertThat(plan).contains("idx_listing_location");
    }

    @Test
    void 제목_일부로_찾고_영문은_대소문자를_가리지_않는다() {
        long keyboard = titled("레오폴드 FC750R 갈축", 126.5360, 33.4996);
        long mouse = titled("로지텍 MX Master 3S", 126.5360, 33.4996);
        long chair = titled("캠핑 의자 2개", 126.5360, 33.4996);

        assertThat(ids(repository.search(keyword("폴드 FC7")))).containsExactly(keyboard);
        assertThat(ids(repository.search(keyword("mx master")))).containsExactly(mouse);
        assertThat(ids(repository.search(keyword("의자")))).containsExactly(chair);
        assertThat(ids(repository.search(keyword("없는물건")))).isEmpty();
    }

    @Test
    void 검색어의_퍼센트와_밑줄은_글자_그대로_찾는다() {
        long percent = titled("미개봉 100% 새것", 126.5360, 33.4996);
        titled("미개봉 1000 새것", 126.5360, 33.4996);
        long underscore = titled("model_x 케이블", 126.5360, 33.4996);
        titled("modelax 케이블", 126.5360, 33.4996);

        assertThat(ids(repository.search(keyword("100%")))).containsExactly(percent);
        assertThat(ids(repository.search(keyword("l_x")))).containsExactly(underscore);
    }

    @Test
    void 검색어는_반경_커서와_같이_걸린다() {
        long a = titled("아이패드 미니 6", 126.5360, 33.4996);
        long b = titled("아이패드 미니 5", 126.5360, 33.4996);
        long c = titled("아이패드 미니 4", 126.5360, 33.4996);
        titled("아이패드 미니 6 (먼 곳)", 126.7500, 33.4996);

        List<Long> first = ids(repository.search(
                new ListingSearchCondition(LNG, LAT, 3_000, category, null, null, null, "아이패드", null, 2)));
        List<Long> next = ids(repository.search(
                new ListingSearchCondition(LNG, LAT, 3_000, category, null, null, null, "아이패드", first.get(1), 2)));
        assertThat(first).containsExactly(c, b);
        assertThat(next).containsExactly(a);
    }

    @Test
    void 제목_검색은_trigram_인덱스를_탄다() {
        // 인덱스를 고를 만큼 제목이 다른 매물을 깔아 둔다 (2만 개)
        jdbc.update("""
                INSERT INTO listing (seller_id, category_id, title, description, price, sale_type, region_name, location)
                SELECT ?, ?, '매물 ' || md5(g::text), '설명', 1000, 'FIXED', '어딘가',
                       ST_SetSRID(ST_MakePoint(126 + random() * 3, 34 + random() * 4), 4326)::geography
                FROM generate_series(1, 20000) g""", seller, category);
        // GIN은 새 행을 대기 목록(pending list)에 모았다가 VACUUM 때 합친다. 대기 목록이 크면 계획기가 인덱스를 피하므로
        // 운영에서 autovacuum이 하는 일을 테스트에서 직접 한다
        jdbc.queryForObject("SELECT gin_clean_pending_list('idx_listing_title_trgm')", Long.class);
        jdbc.execute("ANALYZE listing");

        SqlCapture.SQL.clear();
        repository.search(new ListingSearchCondition(null, null, null, null, null, null, null, "레오폴드", null, 20));
        String plan = explain(lastListingSql(), "%레오폴드%", 20);
        System.out.println("PLAN:\n" + plan);
        assertThat(plan).contains("idx_listing_title_trgm");
    }

    @Test
    void 두글자_이하_검색어는_trigram_인덱스를_피하고_반경으로_좁힌다() {
        jdbc.update("""
                INSERT INTO listing (seller_id, category_id, title, description, price, sale_type, region_name, location)
                SELECT ?, ?, '매물 ' || md5(g::text), '설명', 1000, 'FIXED', '어딘가',
                       ST_SetSRID(ST_MakePoint(126 + random() * 3, 34 + random() * 4), 4326)::geography
                FROM generate_series(1, 20000) g""", seller, category);
        jdbc.queryForObject("SELECT gin_clean_pending_list('idx_listing_title_trgm')", Long.class);
        jdbc.execute("ANALYZE listing");
        long chair = titled("캠핑 의자", 126.5360, 33.4996);

        SqlCapture.SQL.clear();
        assertThat(ids(repository.search(
                new ListingSearchCondition(LNG, LAT, 3_000, null, null, null, null, "의자", null, 20)))).contains(chair);
        String plan = explain(lastListingSql(), LNG, LAT, 3_000.0, "%의자%", 20);
        System.out.println("PLAN:\n" + plan);
        assertThat(plan).doesNotContain("idx_listing_title_trgm").contains("idx_listing_location");
    }

    String lastListingSql() {
        return SqlCapture.SQL.stream().filter(s -> s.contains("listing")).reduce((a, b) -> b).orElseThrow();
    }

    /** 바인딩 값을 넣은 SQL의 실행 계획. 문자열은 따옴표로 감싼다 */
    String explain(String sql, Object... params) {
        assertThat(sql.chars().filter(ch -> ch == '?').count()).isEqualTo(params.length);
        String literal = sql;
        for (Object p : params) {
            String v = p instanceof String str ? "'" + str.replace("'", "''") + "'" : p.toString();
            literal = literal.replaceFirst("\\?", java.util.regex.Matcher.quoteReplacement(v));
        }
        return String.join("\n", jdbc.queryForList("EXPLAIN " + literal, String.class));
    }

    ListingSearchCondition keyword(String q) {
        return new ListingSearchCondition(LNG, LAT, 3_000, category, null, null, null, q, null, 20);
    }

    long titled(String title, double lng, double lat) {
        return jdbc.queryForObject("""
                INSERT INTO listing (seller_id, category_id, title, description, price, sale_type, region_name, location)
                VALUES (?, ?, ?, '설명', 10000, 'FIXED', '제주시', ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography)
                RETURNING id""", Long.class, seller, category, title, lng, lat);
    }

    ListingSearchCondition cond(int radius, Long min, Long max, Set<ListingStatus> statuses, Long cursor) {
        return cond(radius, min, max, statuses, cursor, 20);
    }

    ListingSearchCondition cond(int radius, Long min, Long max, Set<ListingStatus> statuses, Long cursor, int size) {
        return new ListingSearchCondition(LNG, LAT, radius, category, min, max, statuses, null, cursor, size);
    }

    List<Long> ids(List<Listing> listings) {
        return listings.stream().map(Listing::getId).toList();
    }

    long listing(long price, double lng, double lat, String status, boolean deleted) {
        Long buyer = status.equals("ON_SALE") ? null : user();
        return jdbc.queryForObject("""
                INSERT INTO listing (seller_id, buyer_id, category_id, title, description, price, sale_type, status,
                                     region_name, location, deleted_at)
                VALUES (?, ?, ?, '매물', '설명', ?, 'FIXED', ?, '제주시',
                        ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, CASE WHEN ? THEN now() END)
                RETURNING id""", Long.class, seller, buyer, category, price, status, lng, lat, deleted);
    }

    long user() {
        return jdbc.queryForObject("INSERT INTO users (kakao_id, nickname) VALUES (?, 'u') RETURNING id",
                Long.class, ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
    }
}
