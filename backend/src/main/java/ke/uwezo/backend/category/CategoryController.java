package ke.uwezo.backend.category;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import ke.uwezo.backend.category.CategoryRepository.CategoryRecord;

@RestController
public class CategoryController {

	private final CategoryService categoryService;

	public CategoryController(CategoryService categoryService) {
		this.categoryService = categoryService;
	}

	@GetMapping("/api/businesses/{businessId}/categories")
	List<CategoryResponse> list(@PathVariable UUID businessId) {
		return categoryService.list(businessId).stream().map(CategoryController::toResponse).toList();
	}

	private static CategoryResponse toResponse(CategoryRecord record) {
		return new CategoryResponse(record.id().toString(), record.businessId().toString(), record.name());
	}

	public record CategoryResponse(String id, String businessId, String name) {
	}

}
