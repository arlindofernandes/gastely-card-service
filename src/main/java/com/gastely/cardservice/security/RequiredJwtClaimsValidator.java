package com.gastely.cardservice.security;

import java.util.UUID;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

public class RequiredJwtClaimsValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error INVALID_REQUIRED_CLAIMS = new OAuth2Error(
            "invalid_token",
            "The token contains invalid required claims",
            null
    );

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        return isValidUuidClaim(jwt, "tenantId") && isValidUuidClaim(jwt, "userId")
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(INVALID_REQUIRED_CLAIMS);
    }

    private boolean isValidUuidClaim(Jwt jwt, String claimName) {
        String claimValue = jwt.getClaimAsString(claimName);

        if (claimValue == null || claimValue.isBlank()) {
            return false;
        }

        try {
            UUID.fromString(claimValue);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
