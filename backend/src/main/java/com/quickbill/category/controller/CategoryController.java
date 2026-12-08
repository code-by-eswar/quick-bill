package com.quickbill.category.controller;

import com.quickbill.category.dto.CategoryRequest;
import com.quickbill.category.dto.CategoryResponse;
import com.quickbill.category.service.CategoryService;

import com.quickbill.common.PaginationUtils;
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

import java.util.Set;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private static final Logger log =
            LoggerFactory.getLogger(CategoryController.class);
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "name", "createdAt", "updatedAt"
    );

    private final CategoryService categoryService;

    @PostMapping
    public ResponseEntity<CategoryResponse> createCategory(
            @Valid @RequestBody CategoryRequest request) {

        log.info("Received request to create category");

        CategoryResponse response =
                categoryService.createCategory(request);

        log.info("Category created successfully");

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
                .body(categoryService.createCategory(request));
    }

    @GetMapping
    public ResponseEntity<Page<CategoryResponse>>
    getAllCategories(
    public ResponseEntity<Page<CategoryResponse>> getAllCategories(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        log.info("Received request to fetch categories - page: {}, size: {}",
                page, size);

        Sort sort = direction.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();

        Pageable pageable = PageRequest.of(page, size, sort);

        return ResponseEntity.ok(
                categoryService.getAllCategories(pageable)
        );
        Pageable pageable = PaginationUtils.createPageable(
                page, size, sortBy, direction, ALLOWED_SORT_FIELDS);
        return ResponseEntity.ok(categoryService.getAllCategories(pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CategoryResponse>
    getCategoryById(@PathVariable Long id) {

        log.info("Received request for category id: {}", id);

        return ResponseEntity.ok(
                categoryService.getCategoryById(id)
        );
    public ResponseEntity<CategoryResponse> getCategoryById(@PathVariable Long id) {
        return ResponseEntity.ok(categoryService.getCategoryById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CategoryResponse>
    updateCategory(
    public ResponseEntity<CategoryResponse> updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody CategoryRequest request) {

        log.info("Received request to update category: {}", id);

        return ResponseEntity.ok(
                categoryService.updateCategory(id, request)
        );
        return ResponseEntity.ok(categoryService.updateCategory(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivateCategory(
            @PathVariable Long id) {

        log.info("Received request to deactivate category: {}", id);

    public ResponseEntity<Void> deactivateCategory(@PathVariable Long id) {
        categoryService.deactivateCategory(id);

        return ResponseEntity.noContent().build();
    }
}