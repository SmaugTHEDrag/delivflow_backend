package com.example.delivflowbackend.auth.controller;

import com.example.delivflowbackend.auth.dto.GoogleLoginExchangeRequest;
import com.example.delivflowbackend.auth.dto.LoginRequest;
import com.example.delivflowbackend.auth.dto.RegisterRequest;
import com.example.delivflowbackend.auth.service.AuthService;
import com.example.delivflowbackend.auth.service.ClientIpResolver;
import com.example.delivflowbackend.common.security.CurrentUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthControllerRateLimitTest {

    @Mock
    private AuthService authService;
    @Mock
    private CurrentUserService currentUserService;

    @Test
    void forwardsResolvedDirectClientIpAndIgnoresUntrustedForwardedFor() {
        AuthController controller = new AuthController(
                authService,
                currentUserService,
                CookieCsrfTokenRepository.withHttpOnlyFalse(),
                new ClientIpResolver("10.0.0.0/8"));

        MockHttpServletRequest httpRequest = new MockHttpServletRequest();
        httpRequest.setRemoteAddr("198.51.100.77");
        httpRequest.addHeader("X-Forwarded-For", "203.0.113.9");

        LoginRequest loginRequest = new LoginRequest("user@example.com", "Password123!");
        RegisterRequest registerRequest = new RegisterRequest(
                "newuser", "new@example.com", "Password123!", "New", "User");
        GoogleLoginExchangeRequest googleRequest = new GoogleLoginExchangeRequest("code", "a".repeat(43), "nonce");

        when(authService.login(loginRequest, "198.51.100.77")).thenReturn(ResponseEntity.ok().build());
        when(authService.register(registerRequest, "198.51.100.77")).thenReturn(ResponseEntity.ok().build());
        when(authService.resendVerification("new@example.com", "198.51.100.77")).thenReturn(ResponseEntity.ok().build());
        when(authService.completeGoogleLogin(googleRequest, "198.51.100.77")).thenReturn(ResponseEntity.ok().build());

        controller.login(loginRequest, httpRequest);
        controller.register(registerRequest, httpRequest);
        controller.resendVerification("new@example.com", httpRequest);
        controller.completeGoogleLogin(googleRequest, httpRequest);

        verify(authService).login(loginRequest, "198.51.100.77");
        verify(authService).register(registerRequest, "198.51.100.77");
        verify(authService).resendVerification("new@example.com", "198.51.100.77");
        verify(authService).completeGoogleLogin(googleRequest, "198.51.100.77");
    }

    @Test
    void forwardsClientIpFromTrustedProxyHeader() {
        AuthController controller = new AuthController(
                authService,
                currentUserService,
                CookieCsrfTokenRepository.withHttpOnlyFalse(),
                new ClientIpResolver("10.0.0.0/8"));

        MockHttpServletRequest httpRequest = new MockHttpServletRequest();
        httpRequest.setRemoteAddr("10.0.1.5");
        httpRequest.addHeader("X-Forwarded-For", "203.0.113.55");

        LoginRequest loginRequest = new LoginRequest("user@example.com", "Password123!");
        when(authService.login(loginRequest, "203.0.113.55")).thenReturn(ResponseEntity.ok().build());

        controller.login(loginRequest, httpRequest);

        verify(authService).login(loginRequest, "203.0.113.55");
    }
}
