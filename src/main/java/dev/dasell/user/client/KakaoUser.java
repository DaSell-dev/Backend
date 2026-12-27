package dev.dasell.user.client;

/** 카카오 회원번호와 프로필. 닉네임과 사진은 사용자가 동의하지 않으면 null. */
public record KakaoUser(long id, String nickname, String profileImageUrl) {
}
