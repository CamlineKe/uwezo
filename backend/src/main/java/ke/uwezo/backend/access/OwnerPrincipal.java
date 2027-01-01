package ke.uwezo.backend.access;

import java.util.UUID;

public record OwnerPrincipal(UUID ownerId, UUID institutionId, String email, String role) {

	public static OwnerPrincipal forOwner(UUID ownerId, String email) {
		return new OwnerPrincipal(ownerId, null, email, "MSME_OWNER");
	}

	public static OwnerPrincipal forInstitution(UUID institutionId, String email) {
		return new OwnerPrincipal(null, institutionId, email, "FINANCIAL_INSTITUTION");
	}

}
