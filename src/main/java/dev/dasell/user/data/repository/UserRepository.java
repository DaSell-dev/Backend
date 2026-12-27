package dev.dasell.user.data.repository;

import dev.dasell.user.data.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByKakaoId(Long kakaoId);

    /**
     * 처음 로그인한 카카오 회원 가입. 같은 kakao_id로 동시에 들어와도 users.kakao_id UNIQUE에 걸린 쪽은
     * 에러 없이 0행이 된다 (먼저 넣은 트랜잭션이 끝날 때까지 기다린 뒤). 그 뒤 다시 조회하면 된다.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            INSERT INTO users (kakao_id, nickname, profile_image_url)
            VALUES (:kakaoId, :nickname, :profileImageUrl)
            ON CONFLICT (kakao_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("kakaoId") long kakaoId, @Param("nickname") String nickname,
                       @Param("profileImageUrl") String profileImageUrl);
}
