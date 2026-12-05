package com.orderflow.inventoryservice.controller;

import com.orderflow.inventoryservice.service.StockReceivingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@RestController
@RequestMapping("/internal/inventory")
public class InventoryAdminController {
    private final StockReceivingService stockReceivingService;
    private final String adminToken;

    public InventoryAdminController(StockReceivingService stockReceivingService,
                                    @Value("${app.inventory.admin-token:}") String adminToken) {
        this.stockReceivingService = stockReceivingService;
        if (!adminToken.isBlank() && adminToken.length() < 32) {
            throw new IllegalArgumentException("INVENTORY_ADMIN_TOKEN must be at least 32 characters");
        }
        this.adminToken = adminToken;
    }

    @PostMapping("/{sku}/receipts")
    public ResponseEntity<Void> receiveStock(@PathVariable String sku,
                                             @RequestHeader(name = "X-Inventory-Admin-Token", required = false)
                                             String providedToken,
                                             @RequestBody StockReceiptRequest request) {
        if (adminToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Inventory receiving is disabled until an admin token is configured");
        }
        if (providedToken == null || !MessageDigest.isEqual(
                adminToken.getBytes(StandardCharsets.UTF_8), providedToken.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid inventory admin token");
        }
        if (request == null || request.quantity() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt quantity must be positive");
        }
        try {
            stockReceivingService.receive(sku, request.quantity());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage(), exception);
        }
        return ResponseEntity.noContent().build();
    }

    public record StockReceiptRequest(int quantity) {
    }
}
