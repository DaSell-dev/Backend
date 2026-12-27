package dev.dasell.category.data.dto.response;

import dev.dasell.category.data.entity.Category;

public record CategoryResponseDto(Long id, String name) {
    public static CategoryResponseDto from(Category category) {
        return new CategoryResponseDto(category.getId(), category.getName());
    }
}
