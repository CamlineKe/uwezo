package ke.uwezo.backend.category;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ke.uwezo.backend.access.AccessService;
import ke.uwezo.backend.business.BusinessRepository;
import ke.uwezo.backend.category.CategoryRepository.CategoryRecord;

@Service
public class CategoryService {

	private final BusinessRepository businessRepository;
	private final CategoryRepository categoryRepository;

	public CategoryService(BusinessRepository businessRepository, CategoryRepository categoryRepository) {
		this.businessRepository = businessRepository;
		this.categoryRepository = categoryRepository;
	}

	@Transactional
	public void seedDefaults(UUID businessId) {
		categoryRepository.seedDefaults(businessId);
	}

	@Transactional
	public List<CategoryRecord> list(UUID businessId) {
		requireOwnedBusiness(businessId);
		List<CategoryRecord> rows = categoryRepository.findByBusinessId(businessId);
		if (rows.isEmpty()) {
			categoryRepository.seedDefaults(businessId);
			return categoryRepository.findByBusinessId(businessId);
		}
		return rows;
	}

	private void requireOwnedBusiness(UUID businessId) {
		businessRepository
			.findByIdAndOwnerId(businessId, AccessService.currentPrincipal().ownerId())
			.orElseThrow(CategoryNotFoundException::new);
	}

}
