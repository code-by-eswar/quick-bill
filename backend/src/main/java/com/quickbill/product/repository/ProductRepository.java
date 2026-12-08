package com.quickbill.product.repository;

import com.quickbill.product.entity.Product;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository
        extends JpaRepository<Product, Long> {
public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByIdAndIsActiveTrue(Long id);

    Optional<Product> findByBarcode(String barcode);

    List<Product> findByNameContainingIgnoreCase(String name);
    Optional<Product> findByBarcodeAndIsActiveTrue(String barcode);

    List<Product> findByNameContainingIgnoreCaseAndIsActiveTrue(String name);

    List<Product> findByIsActiveTrue();

    Page<Product> findByIsActiveTrue(Pageable pageable);

    List<Product> findByStockQuantityLessThanEqual(
            Integer minimumStockLevel);
   @Query("""
       SELECT p
       FROM Product p
       WHERE p.stockQuantity <= p.minimumStockLevel
       AND p.isActive = true
       """)
List<Product> findLowStockProducts();
        }
    boolean existsByCategoryIdAndIsActiveTrue(Long categoryId);

    @Query("""
            SELECT p
            FROM Product p
            WHERE p.stockQuantity <= p.minimumStockLevel
            AND p.isActive = true
            """)
    List<Product> findLowStockProducts();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id IN :ids ORDER BY p.id ASC")
    List<Product> findAllByIdInForUpdate(@Param("ids") List<Long> ids);
}