package dev.dasell.user.data.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 앱이 카카오에서 받은 인가 코드와, 그 코드를 받을 때 쓴 리다이렉트 URI */
public record KakaoLoginRequestDto(
        @NotBlank @Size(max = 500) String code,
        @NotBlank @Size(max = 500) String redirectUri) {
}
