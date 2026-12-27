package dev.dasell.listing.data.dto.response;

import dev.dasell.listing.data.entity.Listing;
import dev.dasell.listing.data.enums.ListingStatus;
import dev.dasell.listing.data.enums.SaleType;

import java.time.Instant;

public record ListingResponseDto(
        Long id,
        Long sellerId,
        Long categoryId,
        String title,
        String description,
        long price,
        SaleType saleType,
        ListingStatus status,
        String regionName,
        Instant createdAt
) {
    public static ListingResponseDto from(Listing l) {
        return new ListingResponseDto(l.getId(), l.getSellerId(), l.getCategoryId(), l.getTitle(),
                l.getDescription(), l.getPrice(), l.getSaleType(), l.getStatus(), l.getRegionName(),
                l.getCreatedAt());
    }
}
