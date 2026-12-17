package com.greenerp.core.category;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.common.ConflictException;
import com.greenerp.core.common.NotFoundException;
import com.greenerp.core.product.ProductRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public List<CategoryDtos.Response> list() {
        return categoryRepository.findAllByOrderByNameAsc().stream().map(CategoryDtos.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public CategoryDtos.Response get(Long id) {
        return CategoryDtos.Response.from(find(id));
    }

    @Transactional
    public CategoryDtos.Response create(CategoryDtos.Request request) {
        if (categoryRepository.existsByNameIgnoreCase(request.name())) {
            throw new ConflictException("Une catégorie nommée « " + request.name() + " » existe déjà");
        }
        Category category = new Category();
        apply(category, request);
        return CategoryDtos.Response.from(categoryRepository.save(category));
    }

    @Transactional
    public CategoryDtos.Response update(Long id, CategoryDtos.Request request) {
        Category category = find(id);
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(request.name(), id)) {
            throw new ConflictException("Une catégorie nommée « " + request.name() + " » existe déjà");
        }
        apply(category, request);
        return CategoryDtos.Response.from(category);
    }

    @Transactional
    public CategoryDtos.Response deactivate(Long id) {
        Category category = find(id);
        if (productRepository.existsByCategoryIdAndActiveTrue(id)) {
            throw new BusinessRuleException("Impossible de désactiver une catégorie qui contient des produits actifs");
        }
        category.setActive(false);
        return CategoryDtos.Response.from(category);
    }

    private Category find(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Catégorie introuvable : " + id));
    }

    private void apply(Category category, CategoryDtos.Request request) {
        category.setName(request.name().trim());
        category.setDescription(request.description());
    }
}
