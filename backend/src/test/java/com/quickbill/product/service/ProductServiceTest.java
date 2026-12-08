package com.quickbill.product.service;

import com.quickbill.cache.ProductCacheService;
import com.quickbill.category.entity.Category;
import com.quickbill.category.repository.CategoryRepository;
import com.quickbill.exception.ResourceNotFoundException;
import com.quickbill.notification.RedisAlertService;
import com.quickbill.product.dto.ProductRequest;
import com.quickbill.product.dto.ProductResponse;
import com.quickbill.product.entity.Product;
import com.quickbill.product.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private RedisAlertService redisAlertService;

    @Mock
    private ProductCacheService productCacheService;

    @InjectMocks
    private ProductService productService;

    @Test
    void createProduct_blankBarcode_normalizesToNull() {
        Category category = Category.builder().id(1L).name("Beverages").isActive(true).build();
        when(categoryRepository.findByIdAndIsActiveTrue(1L)).thenReturn(Optional.of(category));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setId(10L);
            return p;
        });

        ProductRequest request = buildRequest("   ");
        ProductResponse response = productService.createProduct(request);

        assertNull(response.getBarcode());
        verify(productRepository, never()).findByBarcode(any());
    }

    @Test
    void updateProduct_barcodeChangedAndRestocked_evictsBothBarcodesAndClearsAlert() {
        Category category = Category.builder().id(1L).name("Beverages").isActive(true).build();
        Product existing = Product.builder()
                .id(5L)
                .name("Cola")
                .barcode("OLD-111")
                .purchasePrice(new BigDecimal("10.00"))
                .sellingPrice(new BigDecimal("20.00"))
                .stockQuantity(2)
                .minimumStockLevel(5)
                .category(category)
                .isActive(true)
                .build();

        when(productRepository.findByIdAndIsActiveTrue(5L)).thenReturn(Optional.of(existing));
        when(categoryRepository.findByIdAndIsActiveTrue(1L)).thenReturn(Optional.of(category));
        when(productRepository.findByBarcode("NEW-222")).thenReturn(Optional.empty());
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductRequest request = buildRequest("NEW-222");
        request.setStockQuantity(25);

        ProductResponse response = productService.updateProduct(5L, request);

        assertEquals("NEW-222", response.getBarcode());
        verify(productCacheService).evictProduct("OLD-111");
        verify(productCacheService).evictProduct("NEW-222");
        verify(redisAlertService).removeAlert(5L);
    }

    @Test
    void deactivateProduct_evictsCacheAndRemovesAlert() {
        Category category = Category.builder().id(1L).name("Beverages").isActive(true).build();
        Product existing = Product.builder()
                .id(7L)
                .name("Juice")
                .barcode("JUICE-7")
                .category(category)
                .isActive(true)
                .build();

        when(productRepository.findByIdAndIsActiveTrue(7L)).thenReturn(Optional.of(existing));

        productService.deactivateProduct(7L);

        assertFalse(existing.getIsActive());
        verify(productRepository).save(existing);
        verify(productCacheService).evictProduct("JUICE-7");
        verify(redisAlertService).removeAlert(7L);
    }

    @Test
    void getProductById_inactiveOrMissing_throwsNotFound() {
        when(productRepository.findByIdAndIsActiveTrue(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> productService.getProductById(99L));
    }

    private ProductRequest buildRequest(String barcode) {
        ProductRequest req = new ProductRequest();
        req.setName("Cola");
        req.setBarcode(barcode);
        req.setPurchasePrice(new BigDecimal("10.00"));
        req.setSellingPrice(new BigDecimal("20.00"));
        req.setStockQuantity(10);
        req.setMinimumStockLevel(5);
        req.setCategoryId(1L);
        return req;
    }
}

