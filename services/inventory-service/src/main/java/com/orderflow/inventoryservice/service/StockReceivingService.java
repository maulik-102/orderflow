package com.orderflow.inventoryservice.service;

import com.orderflow.inventoryservice.repository.InventoryStockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StockReceivingService {
    private final InventoryStockRepository stockRepository;

    public StockReceivingService(InventoryStockRepository stockRepository) {
        this.stockRepository = stockRepository;
    }

    @Transactional
    public void receive(String sku, int quantity) {
        if (sku == null || sku.isBlank() || sku.length() > 128 || quantity <= 0) {
            throw new IllegalArgumentException("A product ID and positive receipt quantity are required");
        }
        stockRepository.receiveStock(sku.trim(), quantity);
    }
}
