package com.example.delivflowbackend.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record GoogleLoginExchangeRequest(
        @NotBlank
        @Size(max = 4096)
        String code,

        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9._~-]{43,128}")
        String codeVerifier,

        @NotBlank
        @Size(min = 16, max = 256)
        String nonce) {
}
