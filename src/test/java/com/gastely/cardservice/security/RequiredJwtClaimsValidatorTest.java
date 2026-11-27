package com.gastely.cardservice.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class RequiredJwtClaimsValidatorTest {

    private final RequiredJwtClaimsValidator validator = new RequiredJwtClaimsValidator();

    @Test
    void shouldAcceptValidTenantAndUserClaims() {
        assertFalse(validator.validate(jwt(UUID.randomUUID().toString(), UUID.randomUUID().toString())).hasErrors());
    }

    @Test
    void shouldRejectMissingTenantId() {
        assertTrue(validator.validate(jwt(null, UUID.randomUUID().toString())).hasErrors());
    }

    @Test
    void shouldRejectInvalidUserId() {
        assertTrue(validator.validate(jwt(UUID.randomUUID().toString(), "invalid-user-id")).hasErrors());
    }

    private Jwt jwt(String tenantId, String userId) {
        Jwt.Builder builder = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60));

        if (tenantId != null) {
            builder.claim("tenantId", tenantId);
        }

        return builder.claim("userId", userId).build();
    }
}
