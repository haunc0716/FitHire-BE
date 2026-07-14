package com.haunc0716.fithire.configuration;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.auth")
public class AuthProperties {

    private Jwt jwt = new Jwt();
    private Google google = new Google();
    private InternalAdmin internalAdmin = new InternalAdmin();
    private PasswordResetRequest passwordResetRequest = new PasswordResetRequest();

    @NotBlank
    private String refreshCookieName = "refreshToken";

    private boolean refreshCookieSecure = false;

    @Min(1)
    private long passwordResetTokenExpirationMinutes = 30;

    @Min(1)
    private long emailVerificationCodeExpirationMinutes = 10;

    @Min(1)
    private long emailVerificationResendCooldownSeconds = 60;

    @Min(1)
    private int emailVerificationMaxAttempts = 5;

    @Getter
    @Setter
    public static class Jwt {
        private String secret = "";

        private String secretBase64 = "";

        @Min(1)
        private long accessTokenExpirationMinutes = 15;

        @Min(1)
        private long refreshTokenExpirationDays = 30;
    }

    @Getter
    @Setter
    public static class Google {
        @NotBlank
        private String clientId;
    }

    @Getter
    @Setter
    public static class InternalAdmin {
        @NotBlank
        private String email;

        @NotBlank
        private String fullName;

        private String password;
    }

    @Getter
    @Setter
    public static class PasswordResetRequest {
        @Min(1)
        private long cooldownSeconds = 60;

        @Min(1)
        private int maxRequestsPerWindow = 5;

        @Min(1)
        private long requestWindowMinutes = 15;
    }
}
