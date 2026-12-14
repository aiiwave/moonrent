package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import kz.narxoz.carrental.config.RentalQueryService;
import kz.narxoz.carrental.config.RentalRegistrationService;
import kz.narxoz.carrental.config.RentalStatusService;
import kz.narxoz.carrental.domain.BookingPeriod;
import kz.narxoz.carrental.domain.CarBooking;
import kz.narxoz.carrental.domain.RentalId;
import kz.narxoz.carrental.domain.RentalView;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/rental-requests")
@SecurityRequirement(name = "bearerAuth")
public class RentalController {

    private final RentalRegistrationService registration;
    private final RentalQueryService query;
    private final RentalStatusService statusService;

    public RentalController(RentalRegistrationService registration, RentalQueryService query,
                            RentalStatusService status) {
        this.registration = registration;
        this.query = query;
        this.statusService = status;
    }

    @Operation(summary = "Book a car for a period (USER or MANAGER). The caller becomes the customer.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created",
                    content = @Content(schema = @Schema(implementation = RentalResponse.class))),
            @ApiResponse(responseCode = "400", description = "VALIDATION",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHENTICATED: valid token required",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN: ADMIN only reads",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "NOT_FOUND: no such car",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "DUPLICATE: business key already stored, or"
                    + " CAR_UNAVAILABLE: the car is booked for these dates",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RentalResponse> create(@Valid @RequestBody RentalRequest request,
                                                 Authentication authentication) {
        RentalId id = RentalId.newId();
        CarBooking booking = new CarBooking(request.carId(),
                new BookingPeriod(request.startDate(), request.endDate()),
                Boolean.TRUE.equals(request.childSeat()), Boolean.TRUE.equals(request.gps()));
        RentalView booked = registration.book(id, request.businessKey(), booking, authentication.getName());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(id.value()).toUri();
        return ResponseEntity.created(location).body(RentalResponse.from(booked));
    }

    @Operation(summary = "List rental requests: a USER sees only their own, staff and ADMIN see all")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The list, newest first",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = RentalResponse.class)))),
            @ApiResponse(responseCode = "401", description = "UNAUTHENTICATED: valid token required",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping
    public List<RentalResponse> list(Authentication authentication) {
        return query.list(authentication.getName(), isStaff(authentication)).stream()
                .map(RentalResponse::from)
                .toList();
    }

    @Operation(summary = "Read a rental request by its UUID (a USER can read only their own)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Found",
                    content = @Content(schema = @Schema(implementation = RentalResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHENTICATED: valid token required",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "NOT_FOUND (also for somebody else's request)",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/{id}")
    public RentalResponse get(@PathVariable UUID id, Authentication authentication) {
        return RentalResponse.from(query.getFor(id, authentication.getName(), isStaff(authentication)));
    }

    @Operation(summary = "Approve a rental request (REQUESTED to APPROVED). MANAGER only.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Approved, status is now APPROVED",
                    content = @Content(schema = @Schema(implementation = RentalResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHENTICATED: valid token required",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN: not allowed for your role",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "INVALID_TRANSITION: policy forbids the move",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/{id}/approve")
    public RentalResponse approve(@PathVariable UUID id, Authentication authentication) {

        return RentalResponse.from(statusService.approve(id, authentication.getName()));
    }

    @Operation(summary = "Reject a rental request (REQUESTED to REJECTED). MANAGER only.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Rejected",
                    content = @Content(schema = @Schema(implementation = RentalResponse.class))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN: not allowed for your role",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "INVALID_TRANSITION",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/{id}/reject")
    public RentalResponse reject(@PathVariable UUID id, Authentication authentication) {
        return RentalResponse.from(statusService.reject(id, authentication.getName()));
    }

    @Operation(summary = "Hand the car over (APPROVED to RENTED). MANAGER only.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Rented",
                    content = @Content(schema = @Schema(implementation = RentalResponse.class))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN: not allowed for your role",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "INVALID_TRANSITION",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/{id}/rent")
    public RentalResponse rent(@PathVariable UUID id, Authentication authentication) {
        return RentalResponse.from(statusService.handOver(id, authentication.getName()));
    }

    @Operation(summary = "Cancel a rental request. The customer cancels their own, a MANAGER any.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cancelled",
                    content = @Content(schema = @Schema(implementation = RentalResponse.class))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN: not allowed for your role",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "NOT_FOUND (also for somebody else's request)",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "INVALID_TRANSITION",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/{id}/cancel")
    public RentalResponse cancel(@PathVariable UUID id, Authentication authentication) {
        boolean manager = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_MANAGER"));
        return RentalResponse.from(statusService.cancel(id, authentication.getName(), manager));
    }

    private static boolean isStaff(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> !a.getAuthority().equals("ROLE_USER"));
    }
}
