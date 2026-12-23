package io.pulseroute.inventory;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="reservations", uniqueConstraints=@UniqueConstraint(name="uk_reservation_order_product", columnNames={"order_id", "product_id"}))
public class Reservation {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="order_id", nullable=false, length=80) private String orderId;
    @Column(name="product_id", nullable=false) private Long productId;
    @Column(name="qty", nullable=false) private int quantity;
    @Column(nullable=false, length=20) private String status;
    @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
    protected Reservation() {}
    public Reservation(String orderId, Long productId, int quantity) { this.orderId=orderId; this.productId=productId; this.quantity=quantity; this.status="RESERVED"; this.createdAt=Instant.now(); }
    public Long getId() { return id; }
    public String getOrderId() { return orderId; }
    public Long getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public String getStatus() { return status; }
}
