package com.quickbill.product.service;

import com.quickbill.notification.LowStockEmailService;
import com.quickbill.notification.RedisAlertService;
import com.quickbill.product.entity.Product;
import com.quickbill.product.repository.ProductRepository;
import com.quickbill.user.entity.Role;
import com.quickbill.user.entity.User;
import com.quickbill.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LowStockAlertServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RedisAlertService redisAlertService;

    @Mock
    private LowStockEmailService lowStockEmailService;

    @InjectMocks
    private LowStockAlertService lowStockAlertService;

    @Test
    void checkLowStockProducts_multipleAdminsAndDeduplication_emailsAllAdminsOnce() {
        Product lowProduct = Product.builder()
                .id(1L).name("Milk").stockQuantity(2).minimumStockLevel(5).build();
        Product alreadyAlerted = Product.builder()
                .id(2L).name("Bread").stockQuantity(1).minimumStockLevel(5).build();

        User admin1 = User.builder().email("admin1@quickbill.com").role(Role.ADMIN).isActive(true).build();
        User admin2 = User.builder().email("admin2@quickbill.com").role(Role.ADMIN).isActive(true).build();

        when(productRepository.findLowStockProducts()).thenReturn(List.of(lowProduct, alreadyAlerted));
        when(redisAlertService.isAlertAlreadySent(1L)).thenReturn(false);
        when(redisAlertService.isAlertAlreadySent(2L)).thenReturn(true);
        when(userRepository.findByRoleAndIsActiveTrue(Role.ADMIN)).thenReturn(List.of(admin1, admin2));

        lowStockAlertService.checkLowStockProducts();

        verify(lowStockEmailService).sendEmail(
                eq("admin1@quickbill.com"), anyString(), contains("Milk"));
        verify(lowStockEmailService).sendEmail(
                eq("admin2@quickbill.com"), anyString(), contains("Milk"));
        verify(redisAlertService).markAlertAsSent(1L);
        verify(redisAlertService, never()).markAlertAsSent(2L);
    }

    @Test
    void checkLowStockProducts_mailFailure_doesNotMarkRedisAlert() {
        Product lowProduct = Product.builder()
                .id(1L).name("Milk").stockQuantity(2).minimumStockLevel(5).build();
        User admin = User.builder().email("admin@quickbill.com").role(Role.ADMIN).isActive(true).build();

        when(productRepository.findLowStockProducts()).thenReturn(List.of(lowProduct));
        when(redisAlertService.isAlertAlreadySent(1L)).thenReturn(false);
        when(userRepository.findByRoleAndIsActiveTrue(Role.ADMIN)).thenReturn(List.of(admin));
        doThrow(new RuntimeException("SMTP error"))
                .when(lowStockEmailService).sendEmail(anyString(), anyString(), anyString());

        lowStockAlertService.checkLowStockProducts();

        verify(redisAlertService, never()).markAlertAsSent(1L);
    }
}

