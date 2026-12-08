package com.quickbill.billing.controller;

import com.quickbill.billing.dto.BillResponse;
import com.quickbill.billing.dto.CancelBillRequest;
import com.quickbill.billing.dto.CreateBillRequest;
import com.quickbill.billing.dto.SalesSummaryResponse;
import com.quickbill.billing.service.BillService;
import com.quickbill.common.PaginationUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Set;

@RestController
@RequestMapping("/api/bills")
@RequiredArgsConstructor
public class BillController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "billNumber", "totalAmount", "status", "createdAt"
    );

    private final BillService billService;

    @PostMapping
    public ResponseEntity<BillResponse> createBill(
            @Valid @RequestBody CreateBillRequest request,
            Authentication authentication) {
        BillResponse response = billService.createBill(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<Page<BillResponse>> getBills(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            Authentication authentication) {

        Pageable pageable = PaginationUtils.createPageable(
                page, size, sortBy, direction, ALLOWED_SORT_FIELDS);
        return ResponseEntity.ok(billService.getBills(
                pageable,
                authentication.getName(),
                isAdmin(authentication)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BillResponse> getBillById(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(billService.getBillById(
                id,
                authentication.getName(),
                isAdmin(authentication)));
    }

    @GetMapping("/number/{billNumber}")
    public ResponseEntity<BillResponse> getBillByNumber(
            @PathVariable String billNumber,
            Authentication authentication) {
        return ResponseEntity.ok(billService.getBillByNumber(
                billNumber,
                authentication.getName(),
                isAdmin(authentication)));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<BillResponse> cancelBill(
            @PathVariable Long id,
            @Valid @RequestBody CancelBillRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(
                billService.cancelBill(id, request, authentication.getName()));
    }

    @GetMapping("/summary")
    public ResponseEntity<SalesSummaryResponse> getSalesSummary(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(billService.getSalesSummary(from, to));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}

