package com.greenerp.core.order;

import com.greenerp.core.product.Product;
import java.math.BigDecimal;

public record OrderLineDraft(Product product, BigDecimal quantity, BigDecimal unitPrice) {
}
