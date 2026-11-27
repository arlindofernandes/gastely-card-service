package com.gastely.cardservice.card.api;

import java.net.URI;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.gastely.cardservice.card.api.dto.CardResponse;
import com.gastely.cardservice.card.api.dto.CreateCardRequest;
import com.gastely.cardservice.card.api.dto.UpdateCardRequest;
import com.gastely.cardservice.card.api.dto.UpdateCardStatusRequest;
import com.gastely.cardservice.card.service.CardService;
import com.gastely.cardservice.security.AuthenticatedUser;
import com.gastely.cardservice.security.JwtAuthenticatedUserFactory;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/cards")
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;
    private final JwtAuthenticatedUserFactory authenticatedUserFactory;

    @PostMapping
    public ResponseEntity<CardResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateCardRequest request
    ) {
        AuthenticatedUser authenticatedUser = authenticatedUserFactory.create(jwt);
        CardResponse response = cardService.create(authenticatedUser.tenantId(), authenticatedUser.ownerId(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{cardId}")
                .buildAndExpand(response.id())
                .toUri();

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public Page<CardResponse> findAll(
            @AuthenticationPrincipal Jwt jwt,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        AuthenticatedUser authenticatedUser = authenticatedUserFactory.create(jwt);
        return cardService.findAll(authenticatedUser.tenantId(), authenticatedUser.ownerId(), pageable);
    }

    @GetMapping("/{cardId}")
    public CardResponse findById(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID cardId
    ) {
        AuthenticatedUser authenticatedUser = authenticatedUserFactory.create(jwt);
        return cardService.findById(authenticatedUser.tenantId(), authenticatedUser.ownerId(), cardId);
    }

    @PutMapping("/{cardId}")
    public CardResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID cardId,
            @Valid @RequestBody UpdateCardRequest request
    ) {
        AuthenticatedUser authenticatedUser = authenticatedUserFactory.create(jwt);
        return cardService.update(authenticatedUser.tenantId(), authenticatedUser.ownerId(), cardId, request);
    }

    @PatchMapping("/{cardId}/status")
    public CardResponse changeStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID cardId,
            @Valid @RequestBody UpdateCardStatusRequest request
    ) {
        AuthenticatedUser authenticatedUser = authenticatedUserFactory.create(jwt);
        return cardService.changeStatus(authenticatedUser.tenantId(), authenticatedUser.ownerId(), cardId, request);
    }
}
