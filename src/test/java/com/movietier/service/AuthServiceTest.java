//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.movietier.util.ApiException;

import org.junit.jupiter.api.Test;

/** 회원 입력 규칙(요구사항 3.10) */
class AuthServiceTest {

    @Test
    void 아이디_규칙() {
        assertDoesNotThrow(() -> AuthService.validateUsername("dohun_01"));
        assertThrows(ApiException.class, () -> AuthService.validateUsername("abc"));
        assertThrows(ApiException.class, () -> AuthService.validateUsername("Dohun"));
        assertThrows(ApiException.class, () -> AuthService.validateUsername("도훈도훈"));
        assertThrows(ApiException.class, () -> AuthService.validateUsername("a".repeat(21)));
    }

    @Test
    void 비밀번호_규칙() {
        assertDoesNotThrow(() -> AuthService.validatePassword("pass1234"));
        assertThrows(ApiException.class, () -> AuthService.validatePassword("abc"));
        assertThrows(ApiException.class, () -> AuthService.validatePassword("password"));
        assertThrows(ApiException.class, () -> AuthService.validatePassword("12345678"));
        assertThrows(ApiException.class, () -> AuthService.validatePassword(null));
    }
}
