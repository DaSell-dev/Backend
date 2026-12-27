package dev.dasell.offer.data.dto.response;

import dev.dasell.offer.data.entity.TradeOffer;

import java.time.Instant;
import java.time.LocalDate;

/** 제안 기록 한 줄. */
public record OfferResponseDto(
        Long id,
        Long dealId,
        Long proposedBy,
        long price,
        LocalDate tradeDate,
        String place,
        Instant createdAt
) {
    public static OfferResponseDto from(TradeOffer o) {
        return new OfferResponseDto(o.getId(), o.getDealId(), o.getProposedBy(), o.getPrice(), o.getTradeDate(),
                o.getPlace(), o.getCreatedAt());
    }
}
