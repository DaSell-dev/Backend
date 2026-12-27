package dev.dasell.offer.data.dto.response;

import dev.dasell.offer.data.entity.TradeDeal;
import dev.dasell.offer.data.enums.DealCloseReason;
import dev.dasell.offer.data.enums.DealStatus;

import java.time.Instant;
import java.util.List;

/** 거래 진행 상태 + 대기 제안 + 수락된 제안 + 제안 기록(최신순). */
public record DealResponseDto(
        Long id,
        Long chatRoomId,
        Long listingId,
        DealStatus status,
        DealCloseReason closeReason,
        OfferResponseDto pendingOffer,
        OfferResponseDto agreedOffer,
        Instant paymentDueAt,
        List<OfferResponseDto> offers
) {
    public static DealResponseDto of(TradeDeal d, List<OfferResponseDto> offers) {
        OfferResponseDto pending = find(offers, d.getPendingOfferId());
        OfferResponseDto agreed = find(offers, d.getAgreedOfferId());
        return new DealResponseDto(d.getId(), d.getChatRoomId(), d.getListingId(), d.getStatus(), d.getCloseReason(),
                pending, agreed, d.getPaymentDueAt(), offers);
    }

    private static OfferResponseDto find(List<OfferResponseDto> offers, Long id) {
        return id == null ? null : offers.stream().filter(o -> o.id().equals(id)).findFirst().orElse(null);
    }
}
