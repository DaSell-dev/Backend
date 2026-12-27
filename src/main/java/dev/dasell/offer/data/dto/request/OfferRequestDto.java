package dev.dasell.offer.data.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** 가격, 거래일(한국 날짜), 장소. 셋 다 필수. */
public record OfferRequestDto(
        @NotNull @Min(1000) Long price,
        @NotNull LocalDate tradeDate,
        @NotBlank @Size(max = 100) String place
) {
}
