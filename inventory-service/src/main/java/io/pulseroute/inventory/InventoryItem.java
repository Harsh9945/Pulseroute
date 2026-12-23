package io.pulseroute.inventory;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity @Table(name = "inventory")
public class InventoryItem {
    @Id private Long productId;
    private int availableQty;
    private int reservedQty;
    @Version private long version;
    protected InventoryItem() {}
    public Long getProductId() { return productId; }
    public int getAvailableQty() { return availableQty; }
    public int getReservedQty() { return reservedQty; }
    public long getVersion() { return version; }
    public boolean reserve(int quantity) {
        if (quantity < 1 || availableQty < quantity) return false;
        availableQty -= quantity; reservedQty += quantity; return true;
    }
    public void release(int quantity) { if (quantity > 0 && reservedQty >= quantity) { reservedQty -= quantity; availableQty += quantity; } }
}
