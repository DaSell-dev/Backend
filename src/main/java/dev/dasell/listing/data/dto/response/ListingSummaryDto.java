package dev.dasell.listing.data.dto.response;

import dev.dasell.listing.data.entity.Listing;
import dev.dasell.listing.data.enums.ListingStatus;
import dev.dasell.listing.data.enums.SaleType;

import java.time.Instant;

/** 목록 한 줄. 본문은 뺀다. */
public record ListingSummaryDto(
        Long id,
        String title,
        long price,
        SaleType saleType,
        ListingStatus status,
        String regionName,
        Instant createdAt
) {
    public static ListingSummaryDto from(Listing l) {
        return new ListingSummaryDto(l.getId(), l.getTitle(), l.getPrice(), l.getSaleType(), l.getStatus(),
                l.getRegionName(), l.getCreatedAt());
    }
}
