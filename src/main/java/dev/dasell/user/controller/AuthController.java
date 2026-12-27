package dev.dasell.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import dev.dasell.common.response.GlobalResponse;
import dev.dasell.user.data.dto.request.KakaoLoginRequestDto;
import dev.dasell.user.data.dto.request.ReissueRequestDto;
import dev.dasell.user.data.dto.response.TokenResponseDto;
import dev.dasell.user.service.AuthService;
import dev.dasell.user.service.KakaoLoginService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final KakaoLoginService kakaoLoginService;

    @PostMapping("/kakao")
    @Operation(summary = "카카오 로그인. 인가 코드로 로그인하고 처음이면 가입. 토큰 발급")
    public GlobalResponse<TokenResponseDto> kakaoLogin(@Valid @RequestBody KakaoLoginRequestDto request) {
        return kakaoLoginService.login(request);
    }

    @PostMapping("/reissue")
    @Operation(summary = "Refresh Token으로 토큰 재발급")
    public GlobalResponse<TokenResponseDto> reissue(@Valid @RequestBody ReissueRequestDto reissueRequestDto) {
        return authService.reissue(reissueRequestDto);
    }

    @PostMapping("/logout")
    @Operation(summary = "사용자 로그아웃")
    public GlobalResponse<Void> logout(@RequestHeader(HttpHeaders.AUTHORIZATION) String bearerToken) {
        return authService.logout(bearerToken);
    }
}
