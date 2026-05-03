package com.haunc0716.fithire.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.haunc0716.fithire.configuration.AuthProperties;
import com.haunc0716.fithire.dto.auth.model.GoogleUserInfo;
import com.haunc0716.fithire.exception.UnauthorizedException;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class GoogleTokenVerifierService {

    private final GoogleIdTokenVerifier verifier;

    public GoogleTokenVerifierService(AuthProperties authProperties) {
        try {
            this.verifier = new GoogleIdTokenVerifier.Builder(
                    GoogleNetHttpTransport.newTrustedTransport(),
                    GsonFactory.getDefaultInstance()
            ).setAudience(List.of(authProperties.getGoogle().getClientId()))
                    .build();
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot initialize Google token verifier.", ex);
        }
    }

    public GoogleUserInfo verify(String idToken) {
        try {
            GoogleIdToken googleIdToken = verifier.verify(idToken);
            if (googleIdToken == null) {
                throw new UnauthorizedException("Invalid Google id token.");
            }

            GoogleIdToken.Payload payload = googleIdToken.getPayload();
            String email = payload.getEmail();
            boolean emailVerified = Boolean.TRUE.equals(payload.getEmailVerified());

            if (email == null || email.isBlank() || !emailVerified) {
                throw new UnauthorizedException("Google account email is not verified.");
            }

            return new GoogleUserInfo(
                    payload.getSubject(),
                    email,
                    (String) payload.get("name"),
                    (String) payload.get("picture"),
                    true
            );
        } catch (UnauthorizedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new UnauthorizedException("Invalid Google id token.");
        }
    }
}
