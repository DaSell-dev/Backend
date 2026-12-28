package dev.dasell.user.service;

import dev.dasell.common.geo.GeoPoints;
import dev.dasell.common.response.GlobalResponse;
import dev.dasell.user.client.KakaoUser;
import dev.dasell.user.data.dto.request.RegionRequestDto;
import dev.dasell.user.data.dto.response.RegionResponseDto;
import dev.dasell.user.data.entity.User;
import dev.dasell.user.data.exception.UserNotFoundException;
import dev.dasell.user.data.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;

    private static final String DEFAULT_NICKNAME = "다셀 이웃";

    /**
     * 카카오 회원번호로 회원을 찾고, 없으면 가입시킨다.
     * 조회 후 저장만 하면 같은 사람의 첫 로그인이 동시에 두 번 들어올 때 둘 다 "없음"을 본다.
     * 저장은 INSERT ... ON CONFLICT DO NOTHING으로 하고 다시 조회해서, 진 쪽도 에러 없이 같은 회원을 받는다 (docs/records 3번).
     */
    @Transactional
    public User findOrCreateByKakao(KakaoUser kakaoUser) {
        return userRepository.findByKakaoId(kakaoUser.id()).orElseGet(() -> {
            userRepository.insertIfAbsent(kakaoUser.id(), nickname(kakaoUser.nickname()),
                    imageUrl(kakaoUser.profileImageUrl()));
            return userRepository.findByKakaoId(kakaoUser.id()).orElseThrow(UserNotFoundException::new);
        });
    }

    /** 닉네임 동의를 안 했거나 비어 있으면 기본값. users.nickname은 50자까지 */
    private static String nickname(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            return DEFAULT_NICKNAME;
        }
        String stripped = nickname.strip();
        return stripped.codePointCount(0, stripped.length()) <= 50
                ? stripped : stripped.substring(0, stripped.offsetByCodePoints(0, 50));
    }

    /** users.profile_image_url은 500자까지. 넘으면 저장하지 않는다 */
    private static String imageUrl(String url) {
        return url == null || url.isBlank() || url.length() > 500 ? null : url;
    }

    /** 동네 설정. 매물 등록 위치와 검색 기준점이 된다. */
    @Transactional
    public GlobalResponse<RegionResponseDto> changeRegion(Long userId, RegionRequestDto request) {
        User user = userRepository.findById(userId).orElseThrow(UserNotFoundException::new);
        user.changeRegion(request.regionName(), GeoPoints.of(request.lng(), request.lat()));
        return GlobalResponse.ok(new RegionResponseDto(request.regionName(), request.lat(), request.lng()));
    }
}
