package dev.dasell;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 돈과 예약에 관한 규칙을 DB가 직접 막는지 확인한다. */
class SchemaTest extends IntegrationTest {
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    TransactionTemplate tx;

    long seller;
    long listing;

    @BeforeEach
    void setUp() {
        seller = user();
        listing = jdbc.queryForObject("""
                INSERT INTO listing (seller_id, category_id, title, description, price, sale_type, region_name, location)
                VALUES (?, 1, '키보드', '설명', 50000, 'FIXED', '역삼동', 'POINT(127.0365 37.5006)') RETURNING id""",
                Long.class, seller);
    }

    @Test
    void 한_매물에_수락_요청_100개가_동시에_몰려도_예약은_하나() throws Exception {
        List<Long> offers = java.util.stream.IntStream.range(0, 100).mapToObj(i -> offer(user())).toList();
        try (var pool = Executors.newFixedThreadPool(20)) {
            var results = pool.invokeAll(offers.stream().map(id -> (Callable<Boolean>) () -> agree(id)).toList());
            int success = 0;
            for (var r : results) {
                success += r.get() ? 1 : 0;
            }
            assertThat(success).isEqualTo(1);
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM trade_offer WHERE listing_id = ? AND status = 'AGREED'",
                Integer.class, listing)).isEqualTo(1);
    }

    @Test
    void 매물_하나에_살아_있는_주문은_하나() {
        long buyer = user();
        long offer = offer(buyer);
        order(buyer, offer);
        assertThatThrownBy(() -> order(buyer, offer)).hasMessageContaining("uq_orders_active");
        jdbc.update("UPDATE orders SET status = 'FAILED' WHERE listing_id = ?", listing);
        assertThatCode(() -> order(buyer, offer)).doesNotThrowAnyException();
    }

    @Test
    void 원장은_합계가_0이_아니면_커밋되지_않는다() {
        assertThatThrownBy(() -> ledger(10_000, -9_999)).hasStackTraceContaining("is not balanced");
        assertThatCode(() -> ledger(10_000, -10_000)).doesNotThrowAnyException();
    }

    @Test
    void 원장은_고치거나_지울_수_없다() {
        ledger(5_000, -5_000);
        assertThatThrownBy(() -> jdbc.update("UPDATE ledger_entry SET amount = 1"))
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM ledger_entry")).hasMessageContaining("append-only");
    }

    @Test
    void 반경_검색은_범위_안의_매물만_찾는다() {
        String sql = "SELECT count(*) FROM listing WHERE id = ? AND ST_DWithin(location, ST_MakePoint(?, ?)::geography, 3000)";
        assertThat(jdbc.queryForObject(sql, Integer.class, listing, 127.0276, 37.4979)).isEqualTo(1);
        assertThat(jdbc.queryForObject(sql, Integer.class, listing, 126.9780, 37.5665)).isZero();
    }

    private boolean agree(long offerId) {
        return Boolean.TRUE.equals(tx.execute(s -> {
            int reserved = jdbc.update("""
                    UPDATE listing SET status = 'RESERVED',
                        buyer_id = (SELECT buyer_id FROM trade_offer WHERE id = ?)
                    WHERE id = ? AND status = 'ON_SALE'""", offerId, listing);
            if (reserved == 0) {
                return false;
            }
            jdbc.update("UPDATE trade_offer SET status = 'AGREED', agreed_at = now() WHERE id = ?", offerId);
            return true;
        }));
    }

    private long user() {
        return jdbc.queryForObject("INSERT INTO users (kakao_id, nickname) VALUES (?, '회원') RETURNING id",
                Long.class, ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
    }

    private long offer(long buyer) {
        long room = jdbc.queryForObject(
                "INSERT INTO chat_room (listing_id, seller_id, buyer_id) VALUES (?, ?, ?) RETURNING id",
                Long.class, listing, seller, buyer);
        return jdbc.queryForObject("""
                INSERT INTO trade_offer (chat_room_id, listing_id, seller_id, buyer_id, proposed_by, price, trade_date, place)
                VALUES (?, ?, ?, ?, ?, 45000, current_date + 1, '망원역') RETURNING id""",
                Long.class, room, listing, seller, buyer, buyer);
    }

    private void order(long buyer, long offer) {
        jdbc.update("""
                INSERT INTO orders (order_no, listing_id, seller_id, buyer_id, trade_offer_id, amount, trade_date, expires_at)
                VALUES (?, ?, ?, ?, ?, 45000, current_date + 1, now() + interval '10 minutes')""",
                UUID.randomUUID().toString(), listing, seller, buyer, offer);
    }

    private void ledger(long escrow, long buyerPayment) {
        tx.executeWithoutResult(s -> {
            long id = jdbc.queryForObject(
                    "INSERT INTO ledger_transaction (type, business_key) VALUES ('PAYMENT', ?) RETURNING id",
                    Long.class, "PAYMENT:" + UUID.randomUUID());
            String sql = "INSERT INTO ledger_entry (transaction_id, account_id, amount) "
                    + "VALUES (?, (SELECT id FROM ledger_account WHERE type = ?), ?)";
            jdbc.update(sql, id, "ESCROW", escrow);
            jdbc.update(sql, id, "BUYER_PAYMENT", buyerPayment);
        });
    }
}
