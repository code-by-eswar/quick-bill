package com.quickbill.scheduler;

import com.quickbill.product.service.LowStockAlertService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LowStockScheduler {

    private final LowStockAlertService
            lowStockAlertService;
    private static final Logger log =
            LoggerFactory.getLogger(LowStockScheduler.class);

     @Scheduled(cron = "0 * * * * *")
    private final LowStockAlertService lowStockAlertService;

    @Scheduled(cron = "0 * * * * *")
    public void monitorLowStock() {
      System.out.println("SCHEDULER TRIGGERED");
        lowStockAlertService
                .checkLowStockProducts();
        log.debug("Low stock scheduler triggered");
        lowStockAlertService.checkLowStockProducts();
    }
}