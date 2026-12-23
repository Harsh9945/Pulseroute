package io.pulseroute.inventory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

@Service
public class ReservationService {
    private final IdempotencyRecordRepository idempotency;
    private final InventoryRepository inventory;
    private final ReservationRepository reservations;
    public ReservationService(IdempotencyRecordRepository idempotency, InventoryRepository inventory, ReservationRepository reservations) {
        this.idempotency=idempotency; this.inventory=inventory; this.reservations=reservations;
    }
    @Transactional
    public Result reserve(String key, InventoryController.QuantityRequest request) {
        String hash = hash(request.orderId() + "\n" + request.productId() + "\n" + request.quantity());
        idempotency.deleteExpired();
        int claimed = idempotency.claim(key, hash, Instant.now().plus(24, ChronoUnit.HOURS));
        if (claimed == 0) {
            IdempotencyRecord existing = idempotency.findById(key).orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "REQUEST_IN_PROGRESS"));
            if (!MessageDigest.isEqual(existing.getRequestHash().getBytes(StandardCharsets.UTF_8), hash.getBytes(StandardCharsets.UTF_8)))
                return new Result(null, false, 422, "IDEMPOTENCY_KEY_REUSED");
            if ("PROCESSING".equals(existing.getState())) return new Result(null, false, 409, "REQUEST_IN_PROGRESS");
            if ("FAILED".equals(existing.getState())) return new Result(null, true, existing.getFailureStatus(), existing.getFailureCode());
            return new Result(new InventoryController.ReservationView(existing.getReservationId(), existing.getOrderId(), existing.getProductId(), existing.getQuantity(), "RESERVED"), true, 0, null);
        }
        return complete(key, request);
    }
    @Transactional
    protected Result complete(String key, InventoryController.QuantityRequest request) {
        IdempotencyRecord record = idempotency.findById(key).orElseThrow(() -> new IllegalStateException("Idempotency claim disappeared"));
        if (!inventory.existsById(request.productId())) {
            record.failed(404, "NOT_FOUND"); idempotency.save(record); return new Result(null, false, 404, "NOT_FOUND");
        }
        if (inventory.reserveAtomically(request.productId(), request.quantity()) == 0) {
            record.failed(409, "INSUFFICIENT_STOCK"); idempotency.save(record); return new Result(null, false, 409, "INSUFFICIENT_STOCK");
        }
        Reservation reservation = reservations.saveAndFlush(new Reservation(request.orderId(), request.productId(), request.quantity()));
        record.completed(reservation); idempotency.save(record);
        return new Result(new InventoryController.ReservationView(reservation.getId(), reservation.getOrderId(), reservation.getProductId(), reservation.getQuantity(), reservation.getStatus()), false, 0, null);
    }
    private String hash(String body) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    public record Result(InventoryController.ReservationView reservation, boolean replayed, int failureStatus, String failureCode) {}
}
