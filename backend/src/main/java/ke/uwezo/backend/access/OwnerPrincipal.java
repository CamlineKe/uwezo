package ke.uwezo.backend.access;

import java.util.UUID;

public record OwnerPrincipal(UUID ownerId, String email, String role) {
}
