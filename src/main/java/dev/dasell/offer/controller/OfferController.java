package dev.dasell.offer.controller;

import dev.dasell.common.response.GlobalResponse;
import dev.dasell.common.security.SecurityUtil;
import dev.dasell.offer.data.dto.request.OfferRequestDto;
import dev.dasell.offer.data.dto.response.OfferResponseDto;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class OfferController {
    private final OfferService offerService;

    @PostMapping("/listings/{listingId}/offers")
    @Operation(summary = "첫 연락: 가격·거래일·장소 제안과 함께 채팅 시작")
    public GlobalResponse<OfferResponseDto> firstContact(@PathVariable Long listingId,
                                                         @Valid @RequestBody OfferRequestDto request) {
        return offerService.firstContact(SecurityUtil.getUserId(), listingId, request);
    }

    @PostMapping("/chat-rooms/{roomId}/offers")
    @Operation(summary = "역제안. 방의 대기 제안을 교체")
    public GlobalResponse<OfferResponseDto> counter(@PathVariable Long roomId,
                                                    @Valid @RequestBody OfferRequestDto request) {
        return offerService.counter(SecurityUtil.getUserId(), roomId, request);
    }

    @GetMapping("/chat-rooms/{roomId}/offers")
    @Operation(summary = "제안 내역. 최신순")
    public GlobalResponse<List<OfferResponseDto>> history(@PathVariable Long roomId) {
        return offerService.history(SecurityUtil.getUserId(), roomId);
    }

    @PostMapping("/offers/{offerId}/accept")
    @Operation(summary = "수락. 매물 예약, 결제 기한 시작, 다른 구매자 제안 취소")
    public GlobalResponse<OfferResponseDto> accept(@PathVariable Long offerId) {
        return offerService.accept(SecurityUtil.getUserId(), offerId);
    }

    @PostMapping("/offers/{offerId}/reject")
    @Operation(summary = "거절. 제안을 받은 쪽만")
    public GlobalResponse<OfferResponseDto> reject(@PathVariable Long offerId) {
        return offerService.reject(SecurityUtil.getUserId(), offerId);
    }

    @PostMapping("/offers/{offerId}/withdraw")
    @Operation(summary = "철회. 제안한 쪽만")
    public GlobalResponse<OfferResponseDto> withdraw(@PathVariable Long offerId) {
        return offerService.withdraw(SecurityUtil.getUserId(), offerId);
    }
}
