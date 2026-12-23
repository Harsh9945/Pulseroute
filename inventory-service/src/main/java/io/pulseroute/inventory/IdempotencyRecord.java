package io.pulseroute.inventory;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="idempotency_records")
public class IdempotencyRecord {
    @Id @Column(name="idempotency_key", length=36) private String key;
    @Column(name="request_hash", nullable=false, length=64) private String requestHash;
    @Column(nullable=false, length=20) private String state;
    @Column(name="failure_status") private Integer failureStatus;
    @Column(name="failure_code", length=80) private String failureCode;
    @Column(name="reservation_id") private Long reservationId;
    @Column(name="order_id", length=80) private String orderId;
    @Column(name="product_id") private Long productId;
    @Column(name="quantity") private Integer quantity;
    @Column(name="expires_at", nullable=false) private Instant expiresAt;
    protected IdempotencyRecord() {}
    public IdempotencyRecord(String key, String requestHash, Instant expiresAt) { this.key=key; this.requestHash=requestHash; this.state="PROCESSING"; this.expiresAt=expiresAt; }
    public String getRequestHash() { return requestHash; }
    public String getState() { return state; }
    public Integer getFailureStatus() { return failureStatus; }
    public String getFailureCode() { return failureCode; }
    public Long getReservationId() { return reservationId; }
    public String getOrderId() { return orderId; }
    public Long getProductId() { return productId; }
    public Integer getQuantity() { return quantity; }
    public void failed(int status, String code) { state="FAILED"; failureStatus=status; failureCode=code; }
    public void completed(Reservation reservation) { state="COMPLETED"; reservationId=reservation.getId(); orderId=reservation.getOrderId(); productId=reservation.getProductId(); quantity=reservation.getQuantity(); }
}
