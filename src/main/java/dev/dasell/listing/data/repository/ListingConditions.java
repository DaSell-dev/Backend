package dev.dasell.listing.data.repository;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import dev.dasell.listing.data.enums.ListingStatus;

import java.util.Collection;

import static dev.dasell.listing.data.entity.QListing.listing;

/**
 * 매물 조회에서 반복되는 조건. 값이 없으면 null을 돌려주고, QueryDSL where()는 null 조건을 건너뛴다.
 * 검색, 내 판매 목록, 관리자 화면이 같은 조건을 쓴다.
 */
public final class ListingConditions {
    private ListingConditions() {
    }

    /** 삭제 안 된 매물. 모든 조회의 기본 조건. */
    public static BooleanExpression notDeleted() {
        return listing.deletedAt.isNull();
    }

    public static BooleanExpression categoryEq(Long categoryId) {
        return categoryId == null ? null : listing.categoryId.eq(categoryId);
    }

    public static BooleanExpression statusIn(Collection<ListingStatus> statuses) {
        return statuses == null || statuses.isEmpty() ? null : listing.status.in(statuses);
    }

    public static BooleanExpression priceGoe(Long min) {
        return min == null ? null : listing.price.goe(min);
    }

    public static BooleanExpression priceLoe(Long max) {
        return max == null ? null : listing.price.loe(max);
    }

    public static BooleanExpression sellerEq(Long sellerId) {
        return sellerId == null ? null : listing.sellerId.eq(sellerId);
    }

    /** 이보다 짧은 검색어는 trigram을 못 뽑는다 */
    static final int TRIGRAM_MIN_LENGTH = 3;

    /**
     * 제목 부분 검색(대소문자 무시). 검색어의 %, _ 는 글자 그대로 찾도록 이스케이프한다.
     * <p>
     * 3글자 이상은 idx_listing_title_trgm(gin_trgm_ops)이 ILIKE를 인덱스로 처리한다.
     * 2글자 이하는 trigram을 못 뽑아서 trigram 인덱스를 타면 인덱스 전체를 훑어 오히려 느려진다(docs/records 2번, 최대 약 5배).
     * 그래서 제목을 식으로 감싸 계획기가 trigram 인덱스를 고르지 못하게 하고, 반경(GIST)으로 좁힌 뒤 거른다.
     */
    public static BooleanExpression titleContains(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String pattern = "%" + escapeLike(keyword) + "%";
        if (keyword.codePointCount(0, keyword.length()) < TRIGRAM_MIN_LENGTH) {
            return Expressions.booleanTemplate("concat({0}, '') ilike {1} escape '!'", listing.title, pattern);
        }
        return Expressions.booleanTemplate("{0} ilike {1} escape '!'", listing.title, pattern);
    }

    static String escapeLike(String s) {
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    /** 커서 페이지: id가 cursor보다 작은 것. 최신순 목록에 쓴다. */
    public static BooleanExpression idLt(Long cursor) {
        return cursor == null ? null : listing.id.lt(cursor);
    }

    /**
     * 반경 radiusMeters 안. geography끼리 ST_DWithin을 써야 미터 단위이고 GIST 인덱스(idx_listing_location)를 탄다.
     * 좌표는 숫자로 넘겨서 DB 안에서 geography를 만든다.
     */
    public static BooleanExpression within(Double lng, Double lat, Integer radiusMeters) {
        if (lng == null || lat == null || radiusMeters == null) {
            return null;
        }
        return Expressions.booleanTemplate(
                "function('ST_DWithin', {0}, function('geography', function('ST_SetSRID', function('ST_MakePoint', {1}, {2}), 4326)), {3}) = true",
                listing.location, lng, lat, radiusMeters.doubleValue());
    }
}
