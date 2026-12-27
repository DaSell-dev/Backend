package dev.dasell.user.service;

import dev.dasell.common.response.GlobalResponse;
import dev.dasell.user.client.KakaoClient;
import dev.dasell.user.client.KakaoProperties;
import dev.dasell.user.client.KakaoUser;
import dev.dasell.user.data.dto.request.KakaoLoginRequestDto;
import dev.dasell.user.data.dto.response.TokenResponseDto;
import dev.dasell.user.data.entity.User;
import dev.dasell.user.data.exception.RedirectUriNotAllowedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 카카오 로그인. 이 메서드에는 트랜잭션을 걸지 않는다.
 * 카카오 호출(토큰 교환, 사용자 정보)이 끝난 뒤에 회원 조회·가입 트랜잭션만 짧게 연다.
 */
@Service
@RequiredArgsConstructor
public class KakaoLoginService {
    private final KakaoClient kakaoClient;
    private final KakaoProperties kakaoProperties;
    private final UserService userService;
    private final AuthService authService;

    public GlobalResponse<TokenResponseDto> login(KakaoLoginRequestDto request) {
        // 허용 목록에 없는 주소로는 토큰 교환을 시도하지 않는다
        if (!kakaoProperties.allowsRedirectUri(request.redirectUri())) {
            throw new RedirectUriNotAllowedException();
        }
        String accessToken = kakaoClient.exchangeToken(request.code(), request.redirectUri());
        KakaoUser kakaoUser = kakaoClient.getUser(accessToken);
        User user = userService.findOrCreateByKakao(kakaoUser);
        return GlobalResponse.ok(authService.issueToken(user));
    }
}
