package com.gastely.cardservice.card.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.gastely.cardservice.card.api.dto.CardResponse;
import com.gastely.cardservice.card.service.CardService;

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
                .andExpect(status().isUnauthorized());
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
