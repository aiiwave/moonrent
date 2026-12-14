package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import kz.narxoz.carrental.config.CatalogService;
import kz.narxoz.carrental.domain.BookingPeriod;
import kz.narxoz.carrental.domain.Car;
import kz.narxoz.carrental.domain.CarClass;
import kz.narxoz.carrental.domain.CarSearch;
import kz.narxoz.carrental.domain.Fuel;
import kz.narxoz.carrental.domain.InvalidBookingPeriod;
import kz.narxoz.carrental.domain.Transmission;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/cars")
public class CarController {

    private final CatalogService catalog;

    public CarController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @Operation(summary = "Search the car catalog. Public. Dates keep only cars that are free in that period.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cars, cheapest first unless sorted otherwise",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = CarResponse.class)))),
            @ApiResponse(responseCode = "400", description = "VALIDATION: unknown filter value or bad dates",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping
    public List<CarResponse> search(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) CarClass carClass,
            @RequestParam(required = false) Transmission transmission,
            @RequestParam(required = false) Fuel fuel,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Integer minSeats,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(required = false) String sort) {
        BookingPeriod period = null;
        if (start != null || end != null) {
            period = new BookingPeriod(start, end);
        }
        CarSearch search = new CarSearch(city, carClass, transmission, fuel, minPrice, maxPrice, minSeats, period,
                false, sort);
        return catalog.search(search).stream().map(CarResponse::from).toList();
    }

    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "The whole fleet including hidden cars. MANAGER and ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Every car, newest first",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = CarResponse.class)))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/all")
    public List<CarResponse> fleet() {
        CarSearch everything = new CarSearch(null, null, null, null, null, null, null, null, true, "newest");
        return catalog.search(everything).stream().map(CarResponse::from).toList();
    }

    @Operation(summary = "One car by its UUID. Public.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Found",
                    content = @Content(schema = @Schema(implementation = CarResponse.class))),
            @ApiResponse(responseCode = "404", description = "NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/{id}")
    public CarResponse get(@PathVariable UUID id) {
        return CarResponse.from(catalog.get(id));
    }

    @Operation(summary = "Price for a car and a period, with the length discount and extras. Public.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The quote in KZT",
                    content = @Content(schema = @Schema(implementation = QuoteResponse.class))),
            @ApiResponse(responseCode = "400", description = "VALIDATION: bad dates",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/{id}/quote")
    public QuoteResponse quote(
            @PathVariable UUID id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "false") boolean childSeat,
            @RequestParam(defaultValue = "false") boolean gps) {
        return QuoteResponse.from(catalog.quote(id, new BookingPeriod(start, end), childSeat, gps));
    }

    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Add a car to the fleet. MANAGER only.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created",
                    content = @Content(schema = @Schema(implementation = CarResponse.class))),
            @ApiResponse(responseCode = "400", description = "VALIDATION",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CarResponse> create(@Valid @RequestBody CarRequest request) {
        Car car = catalog.create(request.brand(), request.model(), request.year(), request.carClass(),
                request.transmission(), request.fuel(), request.seats(), request.pricePerDay(), request.photo(),
                request.description(), request.locationId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(car.id()).toUri();
        return ResponseEntity.created(location).body(CarResponse.from(car));
    }

    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Show or hide a car in the catalog. MANAGER only.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Updated",
                    content = @Content(schema = @Schema(implementation = CarResponse.class))),
            @ApiResponse(responseCode = "404", description = "NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PatchMapping(path = "/{id}/active", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CarResponse setActive(@PathVariable UUID id, @Valid @RequestBody ActiveRequest request) {
        return CarResponse.from(catalog.setActive(id, request.active()));
    }
}
