package ke.uwezo.backend.connect;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import ke.uwezo.backend.access.AccessService;
import ke.uwezo.backend.api.ProblemWriter.FieldError;
import ke.uwezo.backend.business.BusinessRepository;
import ke.uwezo.backend.connect.ConnectRepository.ConnectionRecord;

@Service
public class ConnectService {

	private final BusinessRepository businessRepository;
	private final ConnectRepository connectRepository;

	public ConnectService(BusinessRepository businessRepository, ConnectRepository connectRepository) {
		this.businessRepository = businessRepository;
		this.connectRepository = connectRepository;
	}

	public List<ConnectionRecord> list(UUID businessId) {
		requireOwnedBusiness(businessId);
		return connectRepository.findByBusinessId(businessId);
	}

	public ConnectionRecord connect(UUID businessId, String providerCode, String accountRef) {
		requireOwnedBusiness(businessId);
		List<FieldError> errors = new ArrayList<>();
		UUID providerId = connectRepository.findProviderIdByCode(providerCode).orElse(null);
		if (providerId == null) {
			errors.add(new FieldError("providerCode", "missing", "Financial provider is missing."));
		}
		UUID accountId = providerId == null
			? null
			: connectRepository.findAccountId(providerId, accountRef).orElse(null);
		if (accountId == null) {
			errors.add(new FieldError("accountRef", "missing", "Account is missing."));
		}
		if (!errors.isEmpty() || providerId == null || accountId == null) {
			throw new ConnectBlockedException(errors);
		}
		return connectRepository.insert(
			UUID.randomUUID(),
			businessId,
			providerId,
			accountId,
			providerCode,
			accountRef
		);
	}

	public ConnectionRecord disconnect(UUID connectionId) {
		ConnectionRecord current = connectRepository
			.findOwned(connectionId, AccessService.currentPrincipal().ownerId())
			.orElseThrow(ConnectionNotFoundException::new)
			.connection();
		if ("Disconnected".equals(current.status())) {
			return current;
		}
		return connectRepository.markDisconnected(current);
	}

	private void requireOwnedBusiness(UUID businessId) {
		businessRepository
			.findByIdAndOwnerId(businessId, AccessService.currentPrincipal().ownerId())
			.orElseThrow(ConnectionNotFoundException::new);
	}

}
