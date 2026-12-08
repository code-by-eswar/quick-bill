package com.quickbill.cache;

import com.quickbill.product.dto.ProductResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class ProductCacheService {

    private static final Logger log =
            LoggerFactory.getLogger(ProductCacheService.class);

    private static final String PRODUCT_CACHE_KEY =
            "quickbill:product:barcode:";

    private static final long CACHE_TTL_HOURS = 1;

    private final RedisTemplate<String, ProductResponse>
            productRedisTemplate;
    private final RedisTemplate<String, ProductResponse> productRedisTemplate;

    public ProductResponse getProductFromCache(
            String barcode) {

        String key = PRODUCT_CACHE_KEY + barcode;

        ProductResponse cached = productRedisTemplate
                .opsForValue()
                .get(key);

        if (cached != null) {
            log.debug("Cache HIT for barcode: {}", barcode);
        } else {
            log.debug("Cache MISS for barcode: {}", barcode);
    public ProductResponse getProductFromCache(String barcode) {
        if (barcode == null || barcode.isBlank()) {
            return null;
        }

        return cached;
        String key = PRODUCT_CACHE_KEY + barcode.trim();
        try {
            ProductResponse cached = productRedisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("Cache HIT for barcode: {}", barcode);
            } else {
                log.debug("Cache MISS for barcode: {}", barcode);
            }
            return cached;
        } catch (RuntimeException ex) {
            log.warn("Redis cache read failed for barcode {}: {}",
                    barcode, ex.getMessage());
            return null;
        }
    }

    public void cacheProduct(
            String barcode,
            ProductResponse product) {

        String key = PRODUCT_CACHE_KEY + barcode;

        productRedisTemplate
                .opsForValue()
                .set(key, product, CACHE_TTL_HOURS, TimeUnit.HOURS);

        log.debug("Cached product with barcode: {} (TTL: {}h)",
                barcode, CACHE_TTL_HOURS);
    public void cacheProduct(String barcode, ProductResponse product) {
        if (barcode == null || barcode.isBlank() || product == null) {
            return;
        }
        String key = PRODUCT_CACHE_KEY + barcode.trim();
        try {
            productRedisTemplate
                    .opsForValue()
                    .set(key, product, CACHE_TTL_HOURS, TimeUnit.HOURS);
            log.debug("Cached product with barcode: {} (TTL: {}h)",
                    barcode, CACHE_TTL_HOURS);
        } catch (RuntimeException ex) {
            log.warn("Redis cache write failed for barcode {}: {}",
                    barcode, ex.getMessage());
        }
    }

    public void evictProduct(String barcode) {

        String key = PRODUCT_CACHE_KEY + barcode;

        productRedisTemplate.delete(key);

        log.debug("Evicted cache for barcode: {}", barcode);
        if (barcode == null || barcode.isBlank()) {
            return;
        }
        String key = PRODUCT_CACHE_KEY + barcode.trim();
        try {
            productRedisTemplate.delete(key);
            log.debug("Evicted cache for barcode: {}", barcode);
        } catch (RuntimeException ex) {
            log.warn("Redis cache eviction failed for barcode {}: {}",
                    barcode, ex.getMessage());
        }
    }
}