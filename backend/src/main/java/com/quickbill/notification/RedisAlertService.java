package com.quickbill.notification;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class RedisAlertService {

    private static final Logger log =
            LoggerFactory.getLogger(RedisAlertService.class);

    private static final String LOW_STOCK_ALERT_KEY =
            "quickbill:alerts:low-stock:";

    private final RedisTemplate<String, String> redisTemplate;

    @Value("${app.alerts.low-stock.ttl-hours:24}")
    private long alertTtlHours;

    public void markAlertAsSent(Long productId) {

        String key =
                LOW_STOCK_ALERT_KEY + productId;

        redisTemplate
                .opsForValue()
                .set(key, "SENT");
        String key = LOW_STOCK_ALERT_KEY + productId;
        try {
            long ttl = alertTtlHours > 0 ? alertTtlHours : 24;
            redisTemplate.opsForValue().set(key, "SENT", ttl, TimeUnit.HOURS);
        } catch (RuntimeException ex) {
            log.warn("Failed to mark low-stock alert in Redis for product {}: {}",
                    productId, ex.getMessage());
        }
    }

    public boolean isAlertAlreadySent(Long productId) {

        String key =
                LOW_STOCK_ALERT_KEY + productId;

        return Boolean.TRUE.equals(
                redisTemplate.hasKey(key));
        String key = LOW_STOCK_ALERT_KEY + productId;
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(key));
        } catch (RuntimeException ex) {
            log.warn("Failed to read low-stock alert flag from Redis for product {}: {}",
                    productId, ex.getMessage());
            return false;
        }
    }

    public void removeAlert(Long productId) {

    String key =
            LOW_STOCK_ALERT_KEY + productId;

    redisTemplate.delete(key);
        String key = LOW_STOCK_ALERT_KEY + productId;
        try {
            redisTemplate.delete(key);
        } catch (RuntimeException ex) {
            log.warn("Failed to remove low-stock alert from Redis for product {}: {}",
                    productId, ex.getMessage());
        }
    }
}
}