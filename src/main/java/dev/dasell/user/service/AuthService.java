package dev.dasell.user.service;

import dev.dasell.common.response.GlobalResponse;
import dev.dasell.common.security.AuthenticationToken;
import dev.dasell.common.security.JwtTokenProvider;
import dev.dasell.common.security.exception.TokenInvalidException;
import dev.dasell.user.data.dto.request.ReissueRequestDto;
import dev.dasell.user.data.dto.response.TokenResponseDto;
import dev.dasell.user.data.entity.User;
import dev.dasell.user.data.exception.UserNotFoundException;
import dev.dasell.user.data.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final JwtTokenProvider tokenProvider;

    /** 카카오 로그인이 끝난 회원에게 토큰을 발급한다. */
    public TokenResponseDto issueToken(User user) {
        AuthenticationToken token = tokenProvider.generateToken(user.getId(), user.getRole());
        return new TokenResponseDto(token.getAccessToken(), token.getRefreshToken());
    }

    public GlobalResponse<TokenResponseDto> reissue(ReissueRequestDto request) {
        String refreshToken = request.getRefreshToken();
        if (!tokenProvider.validateRefreshToken(refreshToken)) {
            throw new TokenInvalidException();
        }
        String userId = tokenProvider.getUsername(refreshToken);
        if (!tokenProvider.isStoredRefreshToken(userId, refreshToken)) {
            throw new TokenInvalidException();
        }
        User user = userRepository.findById(Long.valueOf(userId)).orElseThrow(UserNotFoundException::new);
        return GlobalResponse.ok(issueToken(user));
    }

    public GlobalResponse<Void> logout(String bearerToken) {
        String accessToken = tokenProvider.resolveToken(bearerToken);
        if (accessToken == null || !tokenProvider.validateAccessToken(accessToken)) {
            throw new TokenInvalidException();
        }
        tokenProvider.invalidateToken(accessToken);
        return GlobalResponse.ok();
    }
}
