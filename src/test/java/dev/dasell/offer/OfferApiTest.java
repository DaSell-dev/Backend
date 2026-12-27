package dev.dasell.offer;

import com.jayway.jsonpath.JsonPath;
import dev.dasell.IntegrationTest;
import dev.dasell.user.data.entity.User;
import dev.dasell.user.data.repository.UserRepository;
import dev.dasell.user.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 거래 제안 API. 첫 연락 → 역제안 → 수락(예약). 진행 상태는 trade_deal, 제안은 기록만. */
class OfferApiTest extends IntegrationTest {
    static final LocalDate TOMORROW = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(1);

    @Autowired
    MockMvc mvc;
    @Autowired
    UserRepository userRepository;
    @Autowired
    AuthService authService;
    @Autowired
    JdbcTemplate jdbc;

    String seller;
    long listing;

    @BeforeEach
    void setUp() throws Exception {
        long category = jdbc.queryForObject("INSERT INTO category (name) VALUES (?) RETURNING id", Long.class,
                "t-" + UUID.randomUUID().toString().substring(0, 8));
        seller = bearer();
        mvc.perform(put("/api/v1/users/me/region").header("Authorization", seller)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"regionName\":\"망원동\",\"lat\":37.556,\"lng\":126.910}"))
                .andExpect(status().isOk());
        String json = mvc.perform(post("/api/v1/listings").header("Authorization", seller)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":" + category + ",\"title\":\"키보드\",\"description\":\"설명\",\"price\":58000}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        listing = ((Number) JsonPath.read(json, "$.data.id")).longValue();
    }

    @Test
    void 첫_연락은_제안과_함께_채팅방과_협상을_만든다() throws Exception {
        String buyer = bearer();
        firstContact(buyer, 55_000, TOMORROW, "망원역 2번 출구")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chatRoomId").exists())
                .andExpect(jsonPath("$.data.status").value("NEGOTIATING"))
                .andExpect(jsonPath("$.data.pendingOffer.place").value("망원역 2번 출구"))
                .andExpect(jsonPath("$.data.pendingOffer.price").value(55_000))
                .andExpect(jsonPath("$.data.offers.length()").value(1));
    }

    @Test
    void 장소가_없거나_거래일이_범위_밖이면_400() throws Exception {
        String buyer = bearer();
        firstContact(buyer, 55_000, TOMORROW, " ").andExpect(status().isBadRequest());
        firstContact(buyer, 55_000, TOMORROW.minusDays(2), "망원역")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("O4001"));
        firstContact(buyer, 55_000, TOMORROW.plusDays(14), "망원역")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("O4001"));
    }

    @Test
    void 본인_매물에는_제안할_수_없다() throws Exception {
        firstContact(seller, 55_000, TOMORROW, "망원역")
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("O4033"));
    }

    @Test
    void 역제안하면_새_제안이_대기_제안이_되고_이전_제안은_기록으로_남는다() throws Exception {
        String buyer = bearer();
        Map<String, Object> first = data(firstContact(buyer, 50_000, TOMORROW, "망원역"));
        long room = num(first, "chatRoomId");
        long firstOffer = pendingId(first);
        Map<String, Object> counter = data(offer(seller, "/api/v1/chat-rooms/" + room + "/offers", 56_000, TOMORROW, "망원역"));
        assertThat(pendingId(counter)).isNotEqualTo(firstOffer);
        mvc.perform(get("/api/v1/chat-rooms/" + room + "/deal").header("Authorization", buyer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.offers.length()").value(2))
                .andExpect(jsonPath("$.data.pendingOffer.price").value(56_000));
        // 이전 제안은 더 이상 수락할 수 없다
        mvc.perform(post("/api/v1/offers/" + firstOffer + "/accept").header("Authorization", seller))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("O4091"));
    }

    @Test
    void 본인이_보낸_제안은_수락할_수_없고_상대는_수락할_수_있다() throws Exception {
        String buyer = bearer();
        long offer = pendingId(data(firstContact(buyer, 55_000, TOMORROW, "망원역")));
        mvc.perform(post("/api/v1/offers/" + offer + "/accept").header("Authorization", buyer))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("O4031"));
        mvc.perform(post("/api/v1/offers/" + offer + "/accept").header("Authorization", seller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESERVED"))
                .andExpect(jsonPath("$.data.agreedOffer.id").value(offer))
                .andExpect(jsonPath("$.data.pendingOffer").doesNotExist())
                .andExpect(jsonPath("$.data.paymentDueAt").exists());
        assertThat(jdbc.queryForObject("SELECT status FROM listing WHERE id = ?", String.class, listing))
                .isEqualTo("RESERVED");
    }

    @Test
    void 수락하면_다른_구매자의_협상은_끝나고_새_제안도_못_한다() throws Exception {
        String a = bearer(), b = bearer();
        Map<String, Object> dealA = data(firstContact(a, 55_000, TOMORROW, "망원역"));
        Map<String, Object> dealB = data(firstContact(b, 54_000, TOMORROW, "망원역"));
        mvc.perform(post("/api/v1/offers/" + pendingId(dealA) + "/accept").header("Authorization", seller))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT close_reason FROM trade_deal WHERE id = ?", String.class, num(dealB, "id")))
                .isEqualTo("OTHER_RESERVED");
        firstContact(bearer(), 58_000, TOMORROW, "망원역")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("O4092"));
    }

    @Test
    void 거절과_철회는_대기_제안만_비우고_협상은_이어진다() throws Exception {
        String buyer = bearer();
        Map<String, Object> d = data(firstContact(buyer, 55_000, TOMORROW, "망원역"));
        long room = num(d, "chatRoomId");
        long o1 = pendingId(d);
        mvc.perform(post("/api/v1/offers/" + o1 + "/reject").header("Authorization", buyer)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/offers/" + o1 + "/reject").header("Authorization", seller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("NEGOTIATING"))
                .andExpect(jsonPath("$.data.pendingOffer").doesNotExist());
        long o2 = pendingId(data(offer(buyer, "/api/v1/chat-rooms/" + room + "/offers", 56_000, TOMORROW, "망원역")));
        mvc.perform(post("/api/v1/offers/" + o2 + "/withdraw").header("Authorization", seller)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/offers/" + o2 + "/withdraw").header("Authorization", buyer)).andExpect(status().isOk());
        mvc.perform(post("/api/v1/offers/" + o2 + "/accept").header("Authorization", seller))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("O4091"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM trade_offer WHERE deal_id = ?", Integer.class, num(d, "id")))
                .isEqualTo(2);
    }

    @Test
    void 구매자_20명의_제안을_동시에_수락해도_예약은_하나() throws Exception {
        int n = 20;
        List<Long> offers = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            offers.add(pendingId(data(firstContact(bearer(), 50_000 + i * 100, TOMORROW, "망원역"))));
        }
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (long offer : offers) {
            results.add(pool.submit(() -> {
                start.await();
                return mvc.perform(post("/api/v1/offers/" + offer + "/accept").header("Authorization", seller))
                        .andReturn().getResponse().getStatus();
            }));
        }
        start.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : results) {
            statuses.add(f.get());
        }
        pool.shutdown();

        assertThat(statuses.stream().filter(s -> s == 200).count()).isEqualTo(1);
        assertThat(statuses.stream().filter(s -> s == 409).count()).isEqualTo(n - 1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM trade_deal WHERE listing_id = ? AND status = 'RESERVED'",
                Integer.class, listing)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM trade_deal WHERE listing_id = ? AND status = 'NEGOTIATING'",
                Integer.class, listing)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT l.buyer_id = d.buyer_id FROM listing l JOIN trade_deal d ON d.listing_id = l.id AND d.status = 'RESERVED'
                 WHERE l.id = ?""", Boolean.class, listing)).isTrue();
    }

    private String bearer() {
        User user = userRepository.save(User.builder()
                .kakaoId(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)).nickname("t").build());
        return "Bearer " + authService.issueToken(user).accessToken();
    }

    private ResultActions firstContact(String token, long price, LocalDate date, String place) throws Exception {
        return offer(token, "/api/v1/listings/" + listing + "/offers", price, date, place);
    }

    private ResultActions offer(String token, String url, long price, LocalDate date, String place) throws Exception {
        return mvc.perform(post(url).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"price\":" + price + ",\"tradeDate\":\"" + date + "\",\"place\":\"" + place + "\"}"));
    }

    private Map<String, Object> data(ResultActions r) throws Exception {
        return JsonPath.read(r.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.data");
    }

    @SuppressWarnings("unchecked")
    private long pendingId(Map<String, Object> deal) {
        return num((Map<String, Object>) deal.get("pendingOffer"), "id");
    }

    private long num(Map<String, Object> m, String key) {
        return ((Number) m.get(key)).longValue();
    }
}
