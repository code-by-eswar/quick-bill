package com.quickbill.category.service;

import com.quickbill.category.dto.CategoryRequest;
import com.quickbill.category.dto.CategoryResponse;
import com.quickbill.category.entity.Category;
import com.quickbill.category.repository.CategoryRepository;
import com.quickbill.exception.ResourceAlreadyExistsException;
import com.quickbill.exception.ResourceNotFoundException;

import com.quickbill.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private static final Logger log =
            LoggerFactory.getLogger(CategoryService.class);

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryResponse createCategory(
            CategoryRequest request) {
    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {
        String normalizedName = request.getName().trim();
        log.info("Creating category with name: {}", normalizedName);

        log.info("Creating category with name: {}",
                request.getName());

        if (categoryRepository.existsByName(
                request.getName())) {

            log.warn("Category already exists: {}",
                    request.getName());

            throw new ResourceAlreadyExistsException(
                    "Category already exists");
        if (categoryRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new ResourceAlreadyExistsException("Category already exists");
        }

        Category category = Category.builder()
                .name(request.getName())
                .name(normalizedName)
                .description(request.getDescription())
                .isActive(true)
                .build();

        Category savedCategory =
                categoryRepository.save(category);

        log.info("Category created successfully with id: {}",
                savedCategory.getId());

        Category savedCategory = categoryRepository.save(category);
        return mapToResponse(savedCategory);
    }

    public Page<CategoryResponse> getAllCategories(
            Pageable pageable) {

        log.info("Fetching categories - page: {}, size: {}",
                pageable.getPageNumber(), pageable.getPageSize());

    @Transactional(readOnly = true)
    public Page<CategoryResponse> getAllCategories(Pageable pageable) {
        return categoryRepository.findByIsActiveTrue(pageable)
                .map(this::mapToResponse);
    }

    public CategoryResponse getCategoryById(
            Long id) {

        log.info("Fetching category with id: {}",
                id);

        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> {

                    log.error("Category not found with id: {}",
                            id);

                    return new ResourceNotFoundException(
                            "Category not found");
                });

    @Transactional(readOnly = true)
    public CategoryResponse getCategoryById(Long id) {
        Category category = categoryRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        return mapToResponse(category);
    }

    public CategoryResponse updateCategory(
            Long id,
            CategoryRequest request) {
    @Transactional
    public CategoryResponse updateCategory(Long id, CategoryRequest request) {
        log.info("Updating category with id: {}", id);

        log.info("Updating category with id: {}",
                id);
        Category category = categoryRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> {
        String normalizedName = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(normalizedName, id)) {
            throw new ResourceAlreadyExistsException("Category already exists");
        }

                    log.error("Category not found with id: {}",
                            id);

                    return new ResourceNotFoundException(
                            "Category not found");
                });

        category.setName(request.getName());
        category.setName(normalizedName);
        category.setDescription(request.getDescription());

        Category updatedCategory =
                categoryRepository.save(category);

        log.info("Category updated successfully: {}",
                updatedCategory.getId());

        return mapToResponse(updatedCategory);
        return mapToResponse(categoryRepository.save(category));
    }

    public void deactivateCategory(
            Long id) {
    @Transactional
    public void deactivateCategory(Long id) {
        log.info("Deactivating category with id: {}", id);

        log.info("Deactivating category with id: {}",
                id);
        Category category = categoryRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> {
        if (productRepository.existsByCategoryIdAndIsActiveTrue(id)) {
            throw new IllegalStateException(
                    "Cannot deactivate category that still has active products");
        }

                    log.error("Category not found with id: {}",
                            id);

                    return new ResourceNotFoundException(
                            "Category not found");
                });

        category.setIsActive(false);

        categoryRepository.save(category);

        log.info("Category deactivated successfully: {}",
                id);
    }

    private CategoryResponse mapToResponse(
            Category category) {

    private CategoryResponse mapToResponse(Category category) {
        return CategoryResponse.builder()
                .id(category.getId())
                .name(category.getName())
                .description(category.getDescription())
                .isActive(category.getIsActive())
                .createdAt(category.getCreatedAt())
                .updatedAt(category.getUpdatedAt())
                .build();
    }
}