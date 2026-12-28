package dev.dasell.category;

import dev.dasell.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CategoryApiTest extends IntegrationTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void 로그인_없이_id_순으로_전부_조회한다() throws Exception {
        // 다른 테스트가 넣은 카테고리도 있으니 DB에서 기대값을 읽는다
        List<Long> ids = jdbc.queryForList("SELECT id FROM category ORDER BY id", Long.class);
        String firstName = jdbc.queryForObject("SELECT name FROM category ORDER BY id LIMIT 1", String.class);

        mvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(ids.size())))
                .andExpect(jsonPath("$.data[0].id").value(ids.getFirst()))
                .andExpect(jsonPath("$.data[0].name").value(firstName))
                .andExpect(jsonPath("$.data[%d].id", ids.size() - 1).value(ids.getLast()))
                .andExpect(jsonPath("$.data[0].sortOrder").doesNotExist())
                .andExpect(jsonPath("$.error.code").doesNotExist());
    }

    @Test
    void 기본_카테고리가_들어_있다() throws Exception {
        mvc.perform(get("/api/v1/categories"))
                .andExpect(jsonPath("$.data[?(@.name == '디지털기기')]", hasSize(1)))
                .andExpect(jsonPath("$.data[?(@.name == '기타')]", hasSize(1)));
    }

    @Test
    void 한_시간_캐시_헤더를_준다() throws Exception {
        mvc.perform(get("/api/v1/categories"))
                .andExpect(header().string("Cache-Control", containsString("max-age=3600")))
                .andExpect(header().string("Cache-Control", containsString("public")));
    }

    @Test
    void GET만_공개한다() throws Exception {
        mvc.perform(post("/api/v1/categories")).andExpect(status().isUnauthorized());
    }
}
