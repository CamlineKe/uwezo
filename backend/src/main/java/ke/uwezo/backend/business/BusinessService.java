package ke.uwezo.backend.business;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ke.uwezo.backend.category.CategoryService;

@Service
public class BusinessService {

	private final BusinessRepository businessRepository;
	private final CategoryService categoryService;

	public BusinessService(BusinessRepository businessRepository, CategoryService categoryService) {
		this.businessRepository = businessRepository;
		this.categoryService = categoryService;
	}

	@Transactional
	public BusinessRecord create(UUID ownerId, String name) {
		BusinessRecord created = businessRepository.insert(UUID.randomUUID(), ownerId, name);
		categoryService.seedDefaults(created.id());
		return created;
	}

}
