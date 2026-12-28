package dev.dasell.user.client;

/**
 * 카카오 로그인 REST API. DB 트랜잭션 밖에서 부른다.
 * 실패하면 KakaoAuthFailedException(인가 코드·토큰 문제) 또는 KakaoUnavailableException(카카오 장애, 시간 초과)을 던진다.
 */
public interface KakaoClient {
    /** 인가 코드를 카카오 액세스 토큰으로 바꾼다. redirectUri는 인가 코드를 받을 때 쓴 값과 같아야 한다. */
    String exchangeToken(String code, String redirectUri);

    /** 액세스 토큰으로 회원번호와 프로필을 읽는다. */
    KakaoUser getUser(String accessToken);
}
