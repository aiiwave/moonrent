package kz.narxoz.carrental.domain;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AppUser(UUID id, String username, String email, String fullName, String phone,
                      Role role, AccountStatus status, OffsetDateTime createdAt) {
}
