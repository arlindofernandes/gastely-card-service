package com.gastely.cardservice.card.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.gastely.cardservice.card.api.dto.CardResponse;
import com.gastely.cardservice.card.domain.CardStatus;
import com.gastely.cardservice.card.domain.InvalidCardStatusTransitionException;
import com.gastely.cardservice.card.service.CardService;
import com.gastely.cardservice.card.service.CardNotFoundException;
import com.gastely.cardservice.card.service.DuplicateCardException;

@SpringBootTest
@AutoConfigureMockMvc
class CardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CardService cardService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void shouldRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/v1/cards"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.code").value("unauthorized"));
    }

    @Test
    void shouldExposePublicOpenApiJsonWithCardOperationsAndBearerSecurity() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/cards'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/cards'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/cards/{cardId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/cards/{cardId}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/cards/{cardId}/status'].patch").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.security[0].bearerAuth").exists())
                .andExpect(jsonPath("$.paths['/api/v1/cards'].post.responses.400").exists())
                .andExpect(jsonPath("$.paths['/api/v1/cards'].post.responses.409").exists())
                .andExpect(jsonPath("$.paths['/api/v1/cards/{cardId}'].get.responses.404").exists());
    }

    @Test
    void shouldExposePublicOpenApiYaml() throws Exception {
        mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("openapi:")))
                .andExpect(content().string(containsString("/api/v1/cards:")));
    }

    @Test
    void shouldCreateCardForAuthenticatedUser() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID cardId = UUID.randomUUID();
        when(cardService.create(eq(tenantId), eq(ownerId), any())).thenReturn(cardResponse(cardId));

        mockMvc.perform(post("/api/v1/cards")
                        .with(authenticatedJwt(tenantId, ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequestBody()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/cards/" + cardId));

        verify(cardService).create(eq(tenantId), eq(ownerId), any());
    }

    @Test
    void shouldRejectInvalidRequestBeforeCallingService() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/cards")
                        .with(authenticatedJwt(tenantId, ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financialInstitution\":\"\",\"brand\":\"VISA\",\"creditLimit\":0,\"closingDay\":0,\"dueDay\":32,\"favorite\":false}")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(cardService);
    }

    @Test
    void shouldReturnNotFoundWhenCardDoesNotExist() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID cardId = UUID.randomUUID();
        when(cardService.findById(tenantId, ownerId, cardId)).thenThrow(new CardNotFoundException(cardId));

        mockMvc.perform(get("/api/v1/cards/{cardId}", cardId)
                        .with(authenticatedJwt(tenantId, ownerId)))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.code").value("card-not-found"));
    }

    @Test
    void shouldNotRevealCardOutsideAuthenticatedScope() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID cardId = UUID.randomUUID();
        when(cardService.findById(tenantId, ownerId, cardId)).thenThrow(new CardNotFoundException(cardId));

        mockMvc.perform(get("/api/v1/cards/{cardId}", cardId)
                        .with(authenticatedJwt(tenantId, ownerId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("card-not-found"))
                .andExpect(jsonPath("$.detail").value("The requested card was not found"));
    }

    @Test
    void shouldReturnConflictForDuplicateCard() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        when(cardService.create(eq(tenantId), eq(ownerId), any())).thenThrow(new DuplicateCardException());

        mockMvc.perform(post("/api/v1/cards")
                        .with(authenticatedJwt(tenantId, ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequestBody()))
                .andExpect(status().isConflict())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.code").value("duplicate-card"));
    }

    @Test
    void shouldReturnConflictForInvalidStatusTransition() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID cardId = UUID.randomUUID();
        when(cardService.changeStatus(eq(tenantId), eq(ownerId), eq(cardId), any()))
                .thenThrow(new InvalidCardStatusTransitionException(CardStatus.CANCELED, CardStatus.ACTIVE));

        mockMvc.perform(patch("/api/v1/cards/{cardId}/status", cardId)
                        .with(authenticatedJwt(tenantId, ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isConflict())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.code").value("invalid-card-status-transition"));
    }

    @Test
    void shouldReturnValidationProblemWithFieldErrors() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/cards")
                        .with(authenticatedJwt(tenantId, ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financialInstitution\":\"\",\"brand\":\"VISA\",\"creditLimit\":0,\"closingDay\":0,\"dueDay\":32,\"favorite\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.code").value("validation-error"))
                .andExpect(jsonPath("$.fieldErrors.financialInstitution").exists())
                .andExpect(jsonPath("$.fieldErrors.creditLimit").exists());

        verifyNoInteractions(cardService);
    }

    @Test
    void shouldReturnBadRequestForMalformedJson() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/cards")
                        .with(authenticatedJwt(tenantId, ownerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.code").value("invalid-request"));

        verifyNoInteractions(cardService);
    }

    @Test
    void shouldReturnBadRequestForIncompatiblePathParameter() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/cards/not-a-uuid")
                        .with(authenticatedJwt(tenantId, ownerId)))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.code").value("invalid-request"));

        verifyNoInteractions(cardService);
    }

    @Test
    void shouldRejectInvalidTokenBeforeReachingController() throws Exception {
        when(jwtDecoder.decode("invalid-token")).thenThrow(new JwtValidationException(
                "Invalid token",
                List.of(new OAuth2Error("invalid_token"))
        ));

        mockMvc.perform(get("/api/v1/cards")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.code").value("unauthorized"));

        verifyNoInteractions(cardService);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor authenticatedJwt(UUID tenantId, UUID ownerId) {
        return jwt().jwt(jwt -> jwt
                .claim("tenantId", tenantId.toString())
                .claim("userId", ownerId.toString())
        );
    }

    private String validRequestBody() {
        return """
                {
                  "nickname": "Main card",
                  "financialInstitution": "Gastely Bank",
                  "brand": "VISA",
                  "lastFourDigits": "1234",
                  "creditLimit": 1000.00,
                  "closingDay": 10,
                  "dueDay": 20,
                  "favorite": false
                }
                """;
    }

    private CardResponse cardResponse(UUID cardId) {
        OffsetDateTime now = OffsetDateTime.now();
        return new CardResponse(
                cardId,
                "Main card",
                "Gastely Bank",
                com.gastely.cardservice.card.domain.CardBrand.VISA,
                "1234",
                new BigDecimal("1000.00"),
                (short) 10,
                (short) 20,
                com.gastely.cardservice.card.domain.CardStatus.ACTIVE,
                false,
                now,
                now
        );
    }
}
