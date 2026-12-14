package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import kz.narxoz.carrental.config.UserService;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @Operation(summary = "My profile (any signed-in role)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The caller",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHENTICATED",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return UserResponse.from(users.profile(authentication.getName()));
    }

    @Operation(summary = "Change my name and phone (any signed-in role)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The updated profile",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))),
            @ApiResponse(responseCode = "400", description = "VALIDATION",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "UNAUTHENTICATED",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PatchMapping(path = "/me", consumes = MediaType.APPLICATION_JSON_VALUE)
    public UserResponse updateMe(@Valid @RequestBody ProfileRequest request, Authentication authentication) {
        return UserResponse.from(users.updateProfile(authentication.getName(), request.fullName(), request.phone()));
    }

    @Operation(summary = "All users (MANAGER and ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The list",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = UserResponse.class)))),
            @ApiResponse(responseCode = "401", description = "UNAUTHENTICATED",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping
    public List<UserResponse> list() {
        return users.list().stream().map(UserResponse::from).toList();
    }

    @Operation(summary = "Give a user a role (USER, MANAGER). MANAGER only. Takes effect at the next login.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Updated user",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))),
            @ApiResponse(responseCode = "400", description = "VALIDATION",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN: wrong role, own account, an ADMIN, or granting ADMIN",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PatchMapping(path = "/{id}/role", consumes = MediaType.APPLICATION_JSON_VALUE)
    public UserResponse changeRole(@PathVariable UUID id, @Valid @RequestBody RoleChangeRequest request,
                                   Authentication authentication) {
        return UserResponse.from(users.changeRole(authentication.getName(), id, request.role()));
    }

    @Operation(summary = "Block or unblock a user. MANAGER only. A blocked user cannot log in.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Updated user",
                    content = @Content(schema = @Schema(implementation = UserResponse.class))),
            @ApiResponse(responseCode = "400", description = "VALIDATION",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PatchMapping(path = "/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    public UserResponse changeStatus(@PathVariable UUID id, @Valid @RequestBody StatusChangeRequest request,
                                     Authentication authentication) {
        return UserResponse.from(users.changeStatus(authentication.getName(), id, request.status()));
    }
}
