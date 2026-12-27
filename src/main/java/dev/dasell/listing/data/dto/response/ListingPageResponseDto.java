package dev.dasell.listing.data.dto.response;

import java.util.List;

/** 커서 페이지. nextCursor가 null이면 마지막 페이지다. */
public record ListingPageResponseDto(List<ListingSummaryDto> items, Long nextCursor) {
}
