package dev.dasell.listing.controller;

import dev.dasell.common.response.GlobalResponse;
import dev.dasell.common.security.SecurityUtil;
import dev.dasell.listing.data.dto.request.ListingCreateRequestDto;
import dev.dasell.listing.data.dto.response.ListingPageResponseDto;
import dev.dasell.listing.data.dto.response.ListingResponseDto;
import dev.dasell.listing.service.ListingService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/listings")
@RequiredArgsConstructor
public class ListingController {
    private final ListingService listingService;

    @PostMapping
    @Operation(summary = "매물 등록. 위치는 내 동네")
    public GlobalResponse<ListingResponseDto> create(@Valid @RequestBody ListingCreateRequestDto request) {
        return listingService.create(SecurityUtil.getUserId(), request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "매물 상세")
    public GlobalResponse<ListingResponseDto> get(@PathVariable Long id) {
        return listingService.get(id);
    }

    @GetMapping
    @Operation(summary = "내 동네 반경 검색. q가 있으면 제목 부분 검색. 최신순, 커서 페이지")
    public GlobalResponse<ListingPageResponseDto> search(
            @RequestParam(defaultValue = "3") @Min(1) @Max(10) int radiusKm,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) @Min(0) Long minPrice,
            @RequestParam(required = false) @Min(0) Long maxPrice,
            @RequestParam(defaultValue = "false") boolean onSaleOnly,
            @RequestParam(required = false) @Size(max = 50) String q,
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return listingService.search(SecurityUtil.getUserId(), radiusKm, categoryId, minPrice, maxPrice,
                onSaleOnly, q, cursor, size);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "매물 삭제. 본인, 판매 중일 때만")
    public GlobalResponse<Void> delete(@PathVariable Long id) {
        return listingService.delete(SecurityUtil.getUserId(), id);
    }
}
