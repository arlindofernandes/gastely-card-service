package com.gastely.cardservice.card.api;

import java.net.URI;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ProblemDetail;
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
import org.springdoc.core.annotations.ParameterObject;

import com.gastely.cardservice.card.api.dto.CardResponse;
import com.gastely.cardservice.card.api.dto.CreateCardRequest;
import com.gastely.cardservice.card.api.dto.UpdateCardRequest;
import com.gastely.cardservice.card.api.dto.UpdateCardStatusRequest;
import com.gastely.cardservice.card.service.CardService;
import com.gastely.cardservice.security.AuthenticatedUser;
import com.gastely.cardservice.security.JwtAuthenticatedUserFactory;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/cards")
@RequiredArgsConstructor
@Tag(
        name = "Cards",
        description = "Credit card operations. The tenant and owner are derived from the authenticated JWT and cannot be supplied by clients."
)
@SecurityRequirement(name = "bearerAuth")
public class CardController {

    private final CardService cardService;
    private final JwtAuthenticatedUserFactory authenticatedUserFactory;

    @PostMapping
    @Operation(
            summary = "Create a credit card",
            description = "Creates a card with ACTIVE status. The financial institution and last four digits combination must be unique for the authenticated tenant and owner while the existing card is not canceled."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Card created"),
            @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Duplicate active card", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<CardResponse> create(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Card data. Bean Validation constraints are enforced.", required = true)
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
    @Operation(
            summary = "List authenticated user's cards",
            description = "Returns a paginated list scoped to the tenant and owner represented by the JWT. Default ordering is createdAt descending."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cards retrieved"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public Page<CardResponse> findAll(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        AuthenticatedUser authenticatedUser = authenticatedUserFactory.create(jwt);
        return cardService.findAll(authenticatedUser.tenantId(), authenticatedUser.ownerId(), pageable);
    }

    @GetMapping("/{cardId}")
    @Operation(summary = "Get a card", description = "Returns a card only when it belongs to the authenticated tenant and owner. Cards outside that scope are indistinguishable from nonexistent cards.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Card retrieved"),
            @ApiResponse(responseCode = "400", description = "Invalid card identifier", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Card not found in authenticated scope", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public CardResponse findById(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
            @Parameter(in = ParameterIn.PATH, description = "Card identifier", required = true) @PathVariable UUID cardId
    ) {
        AuthenticatedUser authenticatedUser = authenticatedUserFactory.create(jwt);
        return cardService.findById(authenticatedUser.tenantId(), authenticatedUser.ownerId(), cardId);
    }

    @PutMapping("/{cardId}")
    @Operation(
            summary = "Update a credit card",
            description = "Replaces mutable card data within the authenticated tenant and owner scope. The uniqueness restriction for financial institution and last four digits applies to non-canceled cards."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Card updated"),
            @ApiResponse(responseCode = "400", description = "Invalid request or card identifier", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Card not found in authenticated scope", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Duplicate active card", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public CardResponse update(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
            @Parameter(in = ParameterIn.PATH, description = "Card identifier", required = true) @PathVariable UUID cardId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Updated card data. Bean Validation constraints are enforced.", required = true)
            @Valid @RequestBody UpdateCardRequest request
    ) {
        AuthenticatedUser authenticatedUser = authenticatedUserFactory.create(jwt);
        return cardService.update(authenticatedUser.tenantId(), authenticatedUser.ownerId(), cardId, request);
    }

    @PatchMapping("/{cardId}/status")
    @Operation(
            summary = "Change a card status",
            description = "Requests a status transition within the authenticated tenant and owner scope. Repeating the current status is idempotent and does not update timestamps. Allowed transitions: ACTIVE to BLOCKED, INACTIVE or CANCELED; BLOCKED to ACTIVE, INACTIVE or CANCELED; INACTIVE to ACTIVE or CANCELED. CANCELED is terminal."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status changed or idempotently retained"),
            @ApiResponse(responseCode = "400", description = "Invalid request or card identifier", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid JWT", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Card not found in authenticated scope", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Invalid status transition", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public CardResponse changeStatus(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
            @Parameter(in = ParameterIn.PATH, description = "Card identifier", required = true) @PathVariable UUID cardId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Target card status.", required = true)
            @Valid @RequestBody UpdateCardStatusRequest request
    ) {
        AuthenticatedUser authenticatedUser = authenticatedUserFactory.create(jwt);
        return cardService.changeStatus(authenticatedUser.tenantId(), authenticatedUser.ownerId(), cardId, request);
    }
}
