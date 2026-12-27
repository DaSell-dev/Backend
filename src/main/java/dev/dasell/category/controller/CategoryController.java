package dev.dasell.category.controller;

import dev.dasell.category.data.dto.response.CategoryResponseDto;
import dev.dasell.category.service.CategoryService;
import dev.dasell.common.response.GlobalResponse;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryController {
    /** 카테고리는 배포(마이그레이션)할 때만 바뀐다. 앱과 브라우저가 1시간 동안 다시 묻지 않게 한다. */
    static final Duration MAX_AGE = Duration.ofHours(1);

    private final CategoryService categoryService;

    @GetMapping
    @Operation(summary = "카테고리 목록. 로그인 없이 조회, id 순")
    public ResponseEntity<GlobalResponse<List<CategoryResponseDto>>> getAll() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(MAX_AGE).cachePublic())
                .body(categoryService.getAll());
    }
}
