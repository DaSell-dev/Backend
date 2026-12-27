package dev.dasell.offer.controller;

import dev.dasell.common.response.GlobalResponse;
import dev.dasell.common.security.SecurityUtil;
import dev.dasell.offer.data.dto.request.OfferRequestDto;
import dev.dasell.offer.data.dto.response.DealResponseDto;
import dev.dasell.offer.service.OfferService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 응답은 모두 거래 진행 상태(trade_deal) + 제안 기록. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class OfferController {
    private final OfferService offerService;

    @PostMapping("/listings/{listingId}/offers")
    @Operation(summary = "첫 연락: 가격·거래일·장소 제안과 함께 채팅 시작")
    public GlobalResponse<DealResponseDto> firstContact(@PathVariable Long listingId,
                                                        @Valid @RequestBody OfferRequestDto request) {
        return offerService.firstContact(SecurityUtil.getUserId(), listingId, request);
    }

    @PostMapping("/chat-rooms/{roomId}/offers")
    @Operation(summary = "역제안. 새 제안이 대기 제안이 된다")
    public GlobalResponse<DealResponseDto> counter(@PathVariable Long roomId,
                                                   @Valid @RequestBody OfferRequestDto request) {
        return offerService.counter(SecurityUtil.getUserId(), roomId, request);
    }

    @GetMapping("/chat-rooms/{roomId}/deal")
    @Operation(summary = "거래 진행 상태와 제안 기록")
    public GlobalResponse<DealResponseDto> deal(@PathVariable Long roomId) {
        return offerService.deal(SecurityUtil.getUserId(), roomId);
    }

    @PostMapping("/offers/{offerId}/accept")
    @Operation(summary = "수락. 매물 예약, 결제 기한 시작, 다른 구매자 협상 종료")
    public GlobalResponse<DealResponseDto> accept(@PathVariable Long offerId) {
        return offerService.accept(SecurityUtil.getUserId(), offerId);
    }

    @PostMapping("/offers/{offerId}/reject")
    @Operation(summary = "거절. 대기 제안을 받은 쪽만. 협상은 계속")
    public GlobalResponse<DealResponseDto> reject(@PathVariable Long offerId) {
        return offerService.reject(SecurityUtil.getUserId(), offerId);
    }

    @PostMapping("/offers/{offerId}/withdraw")
    @Operation(summary = "철회. 보낸 쪽만. 협상은 계속")
    public GlobalResponse<DealResponseDto> withdraw(@PathVariable Long offerId) {
        return offerService.withdraw(SecurityUtil.getUserId(), offerId);
    }
}
