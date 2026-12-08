package com.quickbill.product.controller;

import com.quickbill.common.PaginationUtils;
import com.quickbill.product.dto.ProductRequest;
import com.quickbill.product.dto.ProductResponse;
import com.quickbill.product.service.ProductService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private static final Logger log =
            LoggerFactory.getLogger(ProductController.class);
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "name", "purchasePrice", "sellingPrice",
            "stockQuantity", "createdAt", "updatedAt"
    );

    private final ProductService productService;

    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(
            @Valid @RequestBody ProductRequest request) {

        log.info("Received request to create product");

        ProductResponse response =
                productService.createProduct(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
                .body(productService.createProduct(request));
    }

    @GetMapping
    public ResponseEntity<Page<ProductResponse>>
    getAllProducts(
    public ResponseEntity<Page<ProductResponse>> getAllProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        Sort sort = direction.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();

        Pageable pageable = PageRequest.of(page, size, sort);

        return ResponseEntity.ok(
                productService.getAllProducts(pageable)
        );
        Pageable pageable = PaginationUtils.createPageable(
                page, size, sortBy, direction, ALLOWED_SORT_FIELDS);
        return ResponseEntity.ok(productService.getAllProducts(pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse>
    getProductById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                productService.getProductById(id));
    public ResponseEntity<ProductResponse> getProductById(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse>
    updateProduct(
    public ResponseEntity<ProductResponse> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductRequest request) {

        return ResponseEntity.ok(
                productService.updateProduct(id, request));
        return ResponseEntity.ok(productService.updateProduct(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void>
    deactivateProduct(
            @PathVariable Long id) {

    public ResponseEntity<Void> deactivateProduct(@PathVariable Long id) {
        productService.deactivateProduct(id);

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/search")
    public ResponseEntity<List<ProductResponse>>
    searchProducts(
    public ResponseEntity<List<ProductResponse>> searchProducts(
            @RequestParam String name) {

        return ResponseEntity.ok(
                productService.searchProducts(name));
        return ResponseEntity.ok(productService.searchProducts(name));
    }

    @GetMapping("/barcode/{barcode}")
    public ResponseEntity<ProductResponse>
    getProductByBarcode(
    public ResponseEntity<ProductResponse> getProductByBarcode(
            @PathVariable String barcode) {

        return ResponseEntity.ok(
                productService.getProductByBarcode(barcode));
        return ResponseEntity.ok(productService.getProductByBarcode(barcode));
    }

    @GetMapping("/low-stock")
    public ResponseEntity<List<ProductResponse>>
    getLowStockProducts() {

        return ResponseEntity.ok(
                productService.getLowStockProducts()
        );
    public ResponseEntity<List<ProductResponse>> getLowStockProducts() {
        return ResponseEntity.ok(productService.getLowStockProducts());
    }
}