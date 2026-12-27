package dev.dasell.listing.data.repository;

import dev.dasell.listing.data.enums.ListingStatus;

import java.util.Set;

/** 매물 검색 조건. null인 값은 조건에서 빠진다. */
public record ListingSearchCondition(
        Double lng,
        Double lat,
        Integer radiusMeters,
        Long categoryId,
        Long minPrice,
        Long maxPrice,
        Set<ListingStatus> statuses,
        String keyword,
        Long cursor,
        int size
) {
}
