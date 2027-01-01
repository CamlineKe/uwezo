package ke.uwezo.backend.transaction;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ke.uwezo.backend.access.AccessService;
import ke.uwezo.backend.business.BusinessRepository;
import ke.uwezo.backend.category.CategoryRepository;
import ke.uwezo.backend.category.CategoryRepository.CategoryRecord;
import ke.uwezo.backend.transaction.TransactionRepository.TransactionRecord;

@Service
public class TransactionService {

	static final int DEFAULT_LIMIT = 50;
	static final int MAX_LIMIT = 100;

	private final BusinessRepository businessRepository;
	private final TransactionRepository transactionRepository;
	private final CategoryRepository categoryRepository;

	public TransactionService(
			BusinessRepository businessRepository,
			TransactionRepository transactionRepository,
			CategoryRepository categoryRepository) {
		this.businessRepository = businessRepository;
		this.transactionRepository = transactionRepository;
		this.categoryRepository = categoryRepository;
	}

	public List<TransactionRecord> list(UUID businessId, Integer limit) {
		requireOwnedBusiness(businessId);
		return transactionRepository.findByBusinessId(businessId, boundLimit(limit));
	}

	@Transactional
	public TransactionRecord setCategory(UUID transactionId, UUID categoryId) {
		TransactionRecord current = transactionRepository
			.findOwnedForUpdate(transactionId, AccessService.currentPrincipal().ownerId())
			.orElseThrow(TransactionNotFoundException::new)
			.transaction();
		if (categoryId == null) {
			return transactionRepository.updateCategory(current, null, null);
		}
		CategoryRecord category = categoryRepository
			.findOwned(categoryId, current.businessId())
			.orElseThrow(CategoryWriteBlockedException::new);
		return transactionRepository.updateCategory(current, category.id(), category.name());
	}

	private void requireOwnedBusiness(UUID businessId) {
		businessRepository
			.findByIdAndOwnerId(businessId, AccessService.currentPrincipal().ownerId())
			.orElseThrow(TransactionNotFoundException::new);
	}

	private static int boundLimit(Integer limit) {
		if (limit == null) {
			return DEFAULT_LIMIT;
		}
		if (limit < 1 || limit > MAX_LIMIT) {
			throw new InvalidLimitException();
		}
		return limit;
	}

}
