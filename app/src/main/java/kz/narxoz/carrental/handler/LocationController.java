package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.List;
import kz.narxoz.carrental.config.CatalogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/locations")
public class LocationController {

    private final CatalogService catalog;

    public LocationController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @Operation(summary = "Pickup points with coordinates and the number of cars at each. Public.")
    @ApiResponse(responseCode = "200", description = "The pickup points",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = LocationResponse.class))))
    @GetMapping
    public List<LocationResponse> list() {
        return catalog.locations().stream().map(LocationResponse::from).toList();
    }
}
