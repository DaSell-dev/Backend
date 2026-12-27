package dev.dasell.offer.data.dto.response;

import dev.dasell.offer.data.entity.TradeOffer;
import dev.dasell.offer.data.enums.OfferCancelReason;
import dev.dasell.offer.data.enums.OfferStatus;

import java.time.Instant;
import java.time.LocalDate;

public record OfferResponseDto(
        Long id,
        Long chatRoomId,
        Long listingId,
        Long proposedBy,
        long price,
        LocalDate tradeDate,
        String place,
        OfferStatus status,
        OfferCancelReason cancelReason,
        Instant agreedAt,
        Instant paymentDueAt
) {
    public static OfferResponseDto from(TradeOffer o) {
        return new OfferResponseDto(o.getId(), o.getChatRoomId(), o.getListingId(), o.getProposedBy(), o.getPrice(),
                o.getTradeDate(), o.getPlace(), o.getStatus(), o.getCancelReason(), o.getAgreedAt(),
                o.getPaymentDueAt());
    }
}
