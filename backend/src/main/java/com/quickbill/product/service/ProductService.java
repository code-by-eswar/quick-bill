package com.quickbill.product.service;

import com.quickbill.cache.ProductCacheService;
import com.quickbill.category.entity.Category;
import com.quickbill.category.repository.CategoryRepository;
import com.quickbill.exception.ResourceAlreadyExistsException;
import com.quickbill.exception.ResourceNotFoundException;
import com.quickbill.notification.RedisAlertService;
import com.quickbill.product.dto.ProductRequest;
import com.quickbill.product.dto.ProductResponse;
import com.quickbill.product.entity.Product;
import com.quickbill.product.repository.ProductRepository;

import java.util.List;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ProductService {

    private static final Logger log =
            LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final RedisAlertService redisAlertService;
    private final ProductCacheService productCacheService;

    public ProductResponse createProduct(
            ProductRequest request) {
    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        log.info("Creating product: {}", request.getName());

        log.info("Creating product: {}",
                request.getName());
        Category category = categoryRepository
                .findByIdAndIsActiveTrue(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

        Category category = categoryRepository.findById(
                        request.getCategoryId())
                .orElseThrow(() -> {

                    log.error("Category not found: {}",
                            request.getCategoryId());

                    return new ResourceNotFoundException(
                            "Category not found");
                });

        if (request.getBarcode() != null
                && !request.getBarcode().isBlank()
                && productRepository.findByBarcode(
                request.getBarcode()).isPresent()) {

            throw new ResourceAlreadyExistsException(
                    "Barcode already exists");
        String normalizedBarcode = normalizeBarcode(request.getBarcode());
        if (normalizedBarcode != null
                && productRepository.findByBarcode(normalizedBarcode).isPresent()) {
            throw new ResourceAlreadyExistsException("Barcode already exists");
        }

        Product product = Product.builder()
                .name(request.getName())
                .barcode(request.getBarcode())
                .name(request.getName().trim())
                .barcode(normalizedBarcode)
                .purchasePrice(request.getPurchasePrice())
                .sellingPrice(request.getSellingPrice())
                .stockQuantity(request.getStockQuantity())
                .minimumStockLevel(request.getMinimumStockLevel())
                .category(category)
                .isActive(true)
                .build();

        Product savedProduct =
                productRepository.save(product);
        Product savedProduct = productRepository.save(product);
        log.info("Product created successfully: {}", savedProduct.getId());

        log.info("Product created successfully: {}",
                savedProduct.getId());

        return mapToResponse(savedProduct);
    }

    public Page<ProductResponse> getAllProducts(
            Pageable pageable) {

        log.info("Fetching products - page: {}, size: {}",
                pageable.getPageNumber(), pageable.getPageSize());

    @Transactional(readOnly = true)
    public Page<ProductResponse> getAllProducts(Pageable pageable) {
        return productRepository.findByIsActiveTrue(pageable)
                .map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {

        log.info("Fetching product with id: {}", id);

        Product product =
                productRepository.findById(id)
                        .orElseThrow(() -> {

                            log.error("Product not found with id: {}",
                                    id);

                            return new ResourceNotFoundException(
                                    "Product not found");
                        });

        Product product = productRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        return mapToResponse(product);
    }

    public ProductResponse updateProduct(
            Long id,
            ProductRequest request) {

    @Transactional
    public ProductResponse updateProduct(Long id, ProductRequest request) {
        log.info("Updating product with id: {}", id);

        Product product =
                productRepository.findById(id)
                        .orElseThrow(() -> {
        Product product = productRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

                            log.error("Product not found with id: {}",
                                    id);
        Category category = categoryRepository
                .findByIdAndIsActiveTrue(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

                            return new ResourceNotFoundException(
                                    "Product not found");
                        });

        Category category =
                categoryRepository.findById(
                                request.getCategoryId())
                        .orElseThrow(() -> {

                            log.error("Category not found with id: {}",
                                    request.getCategoryId());

                            return new ResourceNotFoundException(
                                    "Category not found");
                        });

        if (request.getBarcode() != null
                && !request.getBarcode().isBlank()) {

            productRepository.findByBarcode(
                            request.getBarcode())
                    .ifPresent(existingProduct -> {

                        if (!existingProduct.getId()
                                .equals(id)) {

                            throw new ResourceAlreadyExistsException(
                                    "Barcode already exists");
        String newBarcode = normalizeBarcode(request.getBarcode());
        if (newBarcode != null) {
            productRepository.findByBarcode(newBarcode)
                    .ifPresent(existing -> {
                        if (!existing.getId().equals(id)) {
                            throw new ResourceAlreadyExistsException("Barcode already exists");
                        }
                    });
        }

        // evict old barcode cache if barcode changed
        String oldBarcode = product.getBarcode();
        if (oldBarcode != null && !oldBarcode.isBlank()) {
            productCacheService.evictProduct(oldBarcode);
        }

        product.setName(request.getName());
        product.setBarcode(request.getBarcode());
        product.setName(request.getName().trim());
        product.setBarcode(newBarcode);
        product.setPurchasePrice(request.getPurchasePrice());
        product.setSellingPrice(request.getSellingPrice());
        product.setStockQuantity(request.getStockQuantity());
        product.setMinimumStockLevel(request.getMinimumStockLevel());
        product.setCategory(category);

        Product updatedProduct =
                productRepository.save(product);
        Product updatedProduct = productRepository.save(product);

        if (updatedProduct.getStockQuantity()
                > updatedProduct.getMinimumStockLevel()) {
        if (oldBarcode != null) {
            productCacheService.evictProduct(oldBarcode);
        }
        if (newBarcode != null && !Objects.equals(oldBarcode, newBarcode)) {
            productCacheService.evictProduct(newBarcode);
        }

            redisAlertService.removeAlert(
                    updatedProduct.getId());
        if (updatedProduct.getStockQuantity() > updatedProduct.getMinimumStockLevel()) {
            redisAlertService.removeAlert(updatedProduct.getId());
        }

        log.info("Product updated successfully: {}",
                updatedProduct.getId());

        log.info("Product updated successfully: {}", updatedProduct.getId());
        return mapToResponse(updatedProduct);
    }

    @Transactional
    public void deactivateProduct(Long id) {

        log.info("Deactivating product with id: {}", id);

        Product product =
                productRepository.findById(id)
                        .orElseThrow(() -> {
        Product product = productRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

                            log.error("Product not found with id: {}",
                                    id);

                            return new ResourceNotFoundException(
                                    "Product not found");
                        });

        product.setIsActive(false);
        productRepository.save(product);

        // evict from barcode cache
        if (product.getBarcode() != null
                && !product.getBarcode().isBlank()) {
        if (product.getBarcode() != null) {
            productCacheService.evictProduct(product.getBarcode());
        }
        redisAlertService.removeAlert(product.getId());

        log.info("Product deactivated successfully: {}", id);
    }

    public List<ProductResponse> searchProducts(
            String name) {

        log.info("Searching products with name: {}", name);

    @Transactional(readOnly = true)
    public List<ProductResponse> searchProducts(String name) {
        if (name == null || name.isBlank()) {
            return List.of();
        }
        return productRepository
                .findByNameContainingIgnoreCase(name)
                .findByNameContainingIgnoreCaseAndIsActiveTrue(name.trim())
                .stream()
                .filter(Product::getIsActive)
                .map(this::mapToResponse)
                .toList();
    }

    public ProductResponse getProductByBarcode(
            String barcode) {
    @Transactional(readOnly = true)
    public ProductResponse getProductByBarcode(String barcode) {
        String normalized = normalizeBarcode(barcode);
        if (normalized == null) {
            throw new ResourceNotFoundException("Product not found");
        }

        log.info("Fetching product by barcode: {}", barcode);

        // check cache first
        ProductResponse cached =
                productCacheService.getProductFromCache(barcode);

        ProductResponse cached = productCacheService.getProductFromCache(normalized);
        if (cached != null) {
            return cached;
        }

        // cache miss — query database
        Product product =
                productRepository.findByBarcode(barcode)
                        .orElseThrow(() -> {
        Product product = productRepository
                .findByBarcodeAndIsActiveTrue(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

                            log.error("Product not found with barcode: {}",
                                    barcode);

                            return new ResourceNotFoundException(
                                    "Product not found");
                        });

        if (!product.getIsActive()) {
            throw new ResourceNotFoundException(
                    "Product not found");
        }

        ProductResponse response = mapToResponse(product);

        // cache the result
        productCacheService.cacheProduct(barcode, response);

        productCacheService.cacheProduct(normalized, response);
        return response;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getLowStockProducts() {

        log.info("Fetching low stock products");

        return productRepository.findLowStockProducts()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private ProductResponse mapToResponse(
            Product product) {
    private String normalizeBarcode(String barcode) {
        if (barcode == null || barcode.isBlank()) {
            return null;
        }
        return barcode.trim();
    }

    private ProductResponse mapToResponse(Product product) {
        return ProductResponse.builder()
                .id(product.getId())
                .name(product.getName())
                .barcode(product.getBarcode())
                .purchasePrice(product.getPurchasePrice())
                .sellingPrice(product.getSellingPrice())
                .stockQuantity(product.getStockQuantity())
                .minimumStockLevel(product.getMinimumStockLevel())
                .isActive(product.getIsActive())
                .categoryId(product.getCategory().getId())
                .categoryName(product.getCategory().getName())
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }
}