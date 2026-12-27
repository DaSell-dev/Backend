package dev.dasell.listing.data.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 매물 등록. 경매 매물은 경매 API에서 따로 만든다. */
public record ListingCreateRequestDto(
        @NotNull Long categoryId,
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 2000) String description,
        @NotNull @Min(1000) Long price
) {
}
