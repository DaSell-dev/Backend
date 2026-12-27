package dev.dasell.listing;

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

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 매물 API. 다른 테스트 매물과 섞이지 않게 테스트마다 울릉도 근처의 서로 다른 지점을 쓴다.
 */
class ListingApiTest extends IntegrationTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    UserRepository userRepository;
    @Autowired
    AuthService authService;
    @Autowired
    JdbcTemplate jdbc;

    long category;
    double lng, lat;
    String seller, buyer;

    @BeforeEach
    void setUp() {
        category = jdbc.queryForObject("INSERT INTO category (name) VALUES (?) RETURNING id", Long.class,
                "t-" + UUID.randomUUID().toString().substring(0, 8));
        lng = 130.80 + ThreadLocalRandom.current().nextDouble(0, 0.5);
        lat = 37.40 + ThreadLocalRandom.current().nextDouble(0, 0.5);
        seller = bearer();
        buyer = bearer();
    }

    @Test
    void 동네를_설정하지_않으면_등록할_수_없다() throws Exception {
        create(seller, 10_000).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("U4001"));
    }

    @Test
    void 등록하면_내_동네_위치로_올라간다() throws Exception {
        region(seller, "울릉읍", lng, lat);
        create(seller, 10_000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.regionName").value("울릉읍"))
                .andExpect(jsonPath("$.data.status").value("ON_SALE"))
                .andExpect(jsonPath("$.data.saleType").value("FIXED"))
                .andExpect(jsonPath("$.data.createdAt").exists());
    }

    @Test
    void 가격이_1000원_미만이거나_없는_카테고리면_400() throws Exception {
        region(seller, "울릉읍", lng, lat);
        create(seller, 999).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/listings").header("Authorization", seller).contentType(MediaType.APPLICATION_JSON)
                        .content(body(-1, 10_000)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("L4001"));
    }

    @Test
    void 반경_안의_매물만_최신순으로_찾고_커서로_넘긴다() throws Exception {
        region(seller, "울릉읍", lng, lat);
        long a = id(create(seller, 10_000));
        long b = id(create(seller, 20_000));
        long c = id(create(seller, 30_000));
        // 약 20km 떨어진 곳의 다른 판매자 매물
        String far = bearer();
        region(far, "먼 동네", lng + 0.23, lat);
        id(create(far, 40_000));

        region(buyer, "울릉읍", lng, lat);
        String first = search(buyer, "radiusKm=3&size=2&categoryId=" + category)
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(first, "$.data.items[*].id");
        assertThat(ids.stream().map(Integer::longValue).toList()).containsExactly(c, b);
        long next = ((Number) JsonPath.read(first, "$.data.nextCursor")).longValue();
        assertThat(next).isEqualTo(b);

        search(buyer, "radiusKm=3&size=2&categoryId=" + category + "&cursor=" + next)
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].id").value(a))
                .andExpect(jsonPath("$.data.nextCursor").value(nullValue()));
    }

    @Test
    void 남의_매물은_지울_수_없다() throws Exception {
        region(seller, "울릉읍", lng, lat);
        long id = id(create(seller, 10_000));
        mvc.perform(delete("/api/v1/listings/" + id).header("Authorization", buyer))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("L4031"));
    }

    @Test
    void 예약된_매물은_지울_수_없다() throws Exception {
        region(seller, "울릉읍", lng, lat);
        long id = id(create(seller, 10_000));
        Long buyerId = jdbc.queryForObject("SELECT id FROM users ORDER BY id DESC LIMIT 1", Long.class);
        jdbc.update("UPDATE listing SET status = 'RESERVED', buyer_id = ? WHERE id = ?", buyerId, id);
        mvc.perform(delete("/api/v1/listings/" + id).header("Authorization", seller))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("L4091"));
    }

    @Test
    void 지운_매물은_상세와_검색에서_사라진다() throws Exception {
        region(seller, "울릉읍", lng, lat);
        long id = id(create(seller, 10_000));
        mvc.perform(delete("/api/v1/listings/" + id).header("Authorization", seller)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/listings/" + id).header("Authorization", buyer))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("L4041"));
        region(buyer, "울릉읍", lng, lat);
        search(buyer, "categoryId=" + category).andExpect(jsonPath("$.data.items", hasSize(0)));
    }

    @Test
    void 반경은_1에서_10km까지만() throws Exception {
        region(buyer, "울릉읍", lng, lat);
        mvc.perform(get("/api/v1/listings?radiusKm=11").header("Authorization", buyer))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 검색어로_제목_일부를_찾고_공백만_있으면_무시한다() throws Exception {
        region(seller, "울릉읍", lng, lat);
        long id = id(create(seller, 10_000));
        region(buyer, "울릉읍", lng, lat);
        search(buyer, "categoryId=" + category + "&q=" + " 보드 ")
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].id").value(id));
        search(buyer, "categoryId=" + category + "&q=" + "마우스").andExpect(jsonPath("$.data.items", hasSize(0)));
        search(buyer, "categoryId=" + category + "&q=" + "   ").andExpect(jsonPath("$.data.items", hasSize(1)));
    }

    @Test
    void 검색어는_50자까지만() throws Exception {
        region(buyer, "울릉읍", lng, lat);
        mvc.perform(get("/api/v1/listings?q=" + "가".repeat(51)).header("Authorization", buyer))
                .andExpect(status().isBadRequest());
    }

    private String bearer() {
        User user = userRepository.save(User.builder()
                .kakaoId(ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE)).nickname("t").build());
        return "Bearer " + authService.issueToken(user).accessToken();
    }

    private void region(String token, String name, double lng, double lat) throws Exception {
        mvc.perform(put("/api/v1/users/me/region").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"regionName\":\"" + name + "\",\"lat\":" + lat + ",\"lng\":" + lng + "}"))
                .andExpect(status().isOk());
    }

    private ResultActions create(String token, long price) throws Exception {
        return mvc.perform(post("/api/v1/listings").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body(category, price)));
    }

    private String body(long categoryId, long price) {
        return "{\"categoryId\":" + categoryId + ",\"title\":\"키보드\",\"description\":\"설명\",\"price\":" + price + "}";
    }

    private ResultActions search(String token, String query) throws Exception {
        return mvc.perform(get("/api/v1/listings?" + query).header("Authorization", token)).andExpect(status().isOk());
    }

    private long id(ResultActions r) throws Exception {
        String json = r.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.data.id")).longValue();
    }
}
