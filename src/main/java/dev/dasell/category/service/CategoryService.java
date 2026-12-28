package dev.dasell.category.service;

import dev.dasell.category.data.dto.response.CategoryResponseDto;
import dev.dasell.category.data.repository.CategoryRepository;
import dev.dasell.common.response.GlobalResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryService {
    private final CategoryRepository categoryRepository;

    @Transactional(readOnly = true)
    public GlobalResponse<List<CategoryResponseDto>> getAll() {
        return GlobalResponse.ok(categoryRepository.findAllByOrderByIdAsc().stream()
                .map(CategoryResponseDto::from)
                .toList());
    }
}
