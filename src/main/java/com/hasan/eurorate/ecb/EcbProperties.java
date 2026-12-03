package com.hasan.eurorate.ecb;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;

import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@ConfigurationProperties(prefix = "eurorate.ecb")
@Validated
public record EcbProperties(
        @NotBlank String url,
        @NotBlank String historyUrl,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout
) {
}
