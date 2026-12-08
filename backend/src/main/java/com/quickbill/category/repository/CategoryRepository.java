package com.quickbill.category.repository; 
package com.quickbill.category.repository;

import com.quickbill.category.entity.Category;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository
        extends JpaRepository<Category, Long> {
public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findByName(String name);
    Optional<Category> findByIdAndIsActiveTrue(Long id);

    boolean existsByName(String name);
    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    List<Category> findByIsActiveTrue();

    Page<Category> findByIsActiveTrue(Pageable pageable);
}