package com.aloc.sai.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(
        name = "uk_users_provider", columnNames = {"provider", "provider_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private AuthProvider provider;

    // 카카오는 회원번호, 애플은 identityToken의 sub
    @Column(nullable = false, updatable = false)
    private String providerId;

    // 탈퇴 시 애플 연동 해제(revoke)에 쓰는 애플 refresh token. 암호화해 저장하며 애플 사용자만 있다.
    @Column(length = 1000)
    private String appleRefreshToken;

    @Column(nullable = false, unique = true, length = 20)
    private String nickname;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(length = 500)
    private String profileImageUrl;

    @Column(length = 50)
    private String statusMessage;

    // 가입 직후에는 비어 있고, 초기 설정에서 등록한다.
    @Column(length = 20)
    private String studentId;

    @Column(length = 50)
    private String department;

    @Column(nullable = false, unique = true, length = 8, updatable = false)
    private String friendCode;

    @Column(nullable = false)
    private boolean marketingAgreed;

    private LocalDateTime marketingAgreedAt;

    public User(AuthProvider provider, String providerId, String nickname, String profileImageUrl, String friendCode) {
        this.provider = provider;
        this.providerId = providerId;
        this.nickname = nickname;
        this.profileImageUrl = profileImageUrl;
        this.friendCode = friendCode;
    }

    // 카카오 사용자를 만드는 편의 생성자
    public User(Long kakaoId, String nickname, String profileImageUrl, String friendCode) {
        this(AuthProvider.KAKAO, String.valueOf(kakaoId), nickname, profileImageUrl, friendCode);
    }

    public void replaceAppleRefreshToken(String encryptedAppleRefreshToken) {
        this.appleRefreshToken = encryptedAppleRefreshToken;
    }

    public boolean isProfileCompleted() {
        return studentId != null && department != null;
    }

    public void updateNickname(String nickname) {
        this.nickname = nickname;
    }

    public void updateStudentId(String studentId) {
        this.studentId = studentId;
    }

    public void updateDepartment(String department) {
        this.department = department;
    }

    public void updateProfileImageUrl(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
    }

    public void updateStatusMessage(String statusMessage) {
        this.statusMessage = statusMessage;
    }

    // 값이 바뀔 때만 동의 일시를 갱신한다. 같은 값이면 기존 일시를 유지한다.
    public void updateMarketingAgreed(boolean marketingAgreed, LocalDateTime now) {
        if (this.marketingAgreed == marketingAgreed) {
            return;
        }
        this.marketingAgreed = marketingAgreed;
        this.marketingAgreedAt = marketingAgreed ? now : null;
    }
}
