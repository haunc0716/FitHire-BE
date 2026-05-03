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

    @NotBlank
    private String refreshCookieName = "refreshToken";

    private boolean refreshCookieSecure = false;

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
    }
}
