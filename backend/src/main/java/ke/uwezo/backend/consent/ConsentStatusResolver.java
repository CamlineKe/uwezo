package ke.uwezo.backend.consent;

import java.time.Instant;

public final class ConsentStatusResolver {

	private ConsentStatusResolver() {
	}

	public static String resolve(Instant expiresAt, Instant revokedAt, Instant now) {
		if (revokedAt != null) {
			return "Revoked";
		}
		if (!expiresAt.isAfter(now)) {
			return "Expired";
		}
		return "Live";
	}

}
