package dev.dasell.listing.data.repository;

import com.querydsl.jpa.impl.JPAQueryFactory;
import dev.dasell.listing.data.entity.Listing;
import dev.dasell.listing.data.enums.ListingStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

import static dev.dasell.listing.data.entity.QListing.listing;
import static dev.dasell.listing.data.repository.ListingConditions.*;

@Repository
@RequiredArgsConstructor
public class ListingQueryRepository {
    private final JPAQueryFactory query;

    /** 동네 매물 검색. 검색어가 있으면 제목 부분 일치. 최신순, 커서 페이지. */
    public List<Listing> search(ListingSearchCondition c) {
        return query.selectFrom(listing)
                .where(
                        notDeleted(),
                        within(c.lng(), c.lat(), c.radiusMeters()),
                        categoryEq(c.categoryId()),
                        priceGoe(c.minPrice()),
                        priceLoe(c.maxPrice()),
                        statusIn(c.statuses()),
                        titleContains(c.keyword()),
                        idLt(c.cursor()))
                .orderBy(listing.id.desc())
                .limit(c.size())
                .fetch();
    }

    /** 내 판매 목록. 검색과 같은 조건을 재사용한다. */
    public List<Listing> findBySeller(Long sellerId, Set<ListingStatus> statuses, Long cursor, int size) {
        return query.selectFrom(listing)
                .where(notDeleted(), sellerEq(sellerId), statusIn(statuses), idLt(cursor))
                .orderBy(listing.id.desc())
                .limit(size)
                .fetch();
    }
}
