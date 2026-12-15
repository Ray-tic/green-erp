package com.greenerp.core.product;

import com.greenerp.core.category.Category;
import com.greenerp.core.category.CategoryRepository;
import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.common.ConflictException;
import com.greenerp.core.common.NotFoundException;
import com.greenerp.core.stock.StockRepository;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final StockRepository stockRepository;

    @Transactional(readOnly = true)
    public List<ProductDtos.Response> list() {
        return productRepository.findAllByOrderByReferenceAsc().stream().map(ProductDtos.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductDtos.Response get(Long id) {
        return ProductDtos.Response.from(find(id));
    }

    @Transactional
    public ProductDtos.Response create(ProductDtos.Request request) {
        if (productRepository.existsByReferenceIgnoreCase(request.reference())) {
            throw new ConflictException("Un produit avec la référence « " + request.reference() + " » existe déjà");
        }
        Product product = new Product();
        apply(product, request);
        return ProductDtos.Response.from(productRepository.save(product));
    }

    @Transactional
    public ProductDtos.Response update(Long id, ProductDtos.Request request) {
        Product product = find(id);
        if (productRepository.existsByReferenceIgnoreCaseAndIdNot(request.reference(), id)) {
            throw new ConflictException("Un produit avec la référence « " + request.reference() + " » existe déjà");
        }
        apply(product, request);
        return ProductDtos.Response.from(product);
    }

    @Transactional
    public ProductDtos.Response deactivate(Long id) {
        Product product = find(id);
        if (stockRepository.existsByProductIdAndQuantityGreaterThan(id, BigDecimal.ZERO)) {
            throw new BusinessRuleException("Impossible de désactiver un produit qui a encore du stock");
        }
        product.setActive(false);
        return ProductDtos.Response.from(product);
    }

    private Product find(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Produit introuvable : " + id));
    }

    private void apply(Product product, ProductDtos.Request request) {
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new NotFoundException("Catégorie introuvable : " + request.categoryId()));
        if (!category.isActive()) {
            throw new BusinessRuleException("La catégorie « " + category.getName() + " » est désactivée");
        }
        product.setReference(request.reference().trim());
        product.setName(request.name().trim());
        product.setDescription(request.description());
        product.setCategory(category);
        product.setUnit(request.unit().trim());
        product.setMinimumThreshold(request.minimumThreshold());
    }
}
