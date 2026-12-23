package io.pulseroute.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface InventoryRepository extends JpaRepository<InventoryItem, Long> {
    @Modifying @Transactional
    @Query("update InventoryItem i set i.availableQty = i.availableQty - :quantity, i.reservedQty = i.reservedQty + :quantity, i.version = i.version + 1 where i.productId = :productId and i.availableQty >= :quantity")
    int reserveAtomically(@Param("productId") Long productId, @Param("quantity") int quantity);
    @Modifying @Transactional
    @Query("update InventoryItem i set i.availableQty = i.availableQty + :quantity, i.reservedQty = i.reservedQty - :quantity, i.version = i.version + 1 where i.productId = :productId and i.reservedQty >= :quantity")
    int releaseAtomically(@Param("productId") Long productId, @Param("quantity") int quantity);
}
