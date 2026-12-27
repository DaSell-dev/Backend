package dev.dasell.user.service;

import dev.dasell.common.geo.GeoPoints;
import dev.dasell.common.response.GlobalResponse;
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

    /** 동네 설정. 매물 등록 위치와 검색 기준점이 된다. */
    @Transactional
    public GlobalResponse<RegionResponseDto> changeRegion(Long userId, RegionRequestDto request) {
        User user = userRepository.findById(userId).orElseThrow(UserNotFoundException::new);
        user.changeRegion(request.regionName(), GeoPoints.of(request.lng(), request.lat()));
        return GlobalResponse.ok(new RegionResponseDto(request.regionName(), request.lat(), request.lng()));
    }
}
