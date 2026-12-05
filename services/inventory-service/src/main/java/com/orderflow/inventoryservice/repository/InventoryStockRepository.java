package com.orderflow.inventoryservice.repository;

import com.orderflow.inventoryservice.entity.InventoryStock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.Modifying;

import java.util.List;
import java.util.Collection;

@Repository
public interface InventoryStockRepository extends JpaRepository<InventoryStock, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select stock from InventoryStock stock where stock.sku in :skus order by stock.sku")
    List<InventoryStock> lockAllBySku(@Param("skus") Collection<String> skus);

    @Modifying
    @Transactional
    @Query(value = "insert into inventory_stock (sku, available, reserved, version) values (:sku, :quantity, 0, 0) on conflict (sku) do update set available = inventory_stock.available + excluded.available, version = inventory_stock.version + 1", nativeQuery = true)
    int receiveStock(@Param("sku") String sku, @Param("quantity") int quantity);
}
