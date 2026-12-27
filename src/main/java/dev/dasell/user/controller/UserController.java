package dev.dasell.user.controller;

import dev.dasell.common.response.GlobalResponse;
import dev.dasell.common.security.SecurityUtil;
import dev.dasell.user.data.dto.request.RegionRequestDto;
import dev.dasell.user.data.dto.response.RegionResponseDto;
import dev.dasell.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @PutMapping("/me/region")
    @Operation(summary = "내 동네 설정")
    public GlobalResponse<RegionResponseDto> changeRegion(@Valid @RequestBody RegionRequestDto request) {
        return userService.changeRegion(SecurityUtil.getUserId(), request);
    }
}
