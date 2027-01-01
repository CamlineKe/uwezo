package ke.uwezo.backend.access;

import java.util.UUID;

public record OwnerRecord(UUID id, String email, String passwordHash, String role) {
}
