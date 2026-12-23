package io.pulseroute.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/inventory")
public class InventoryController {
    private final InventoryRepository inventory;
    private final ReservationService reservations;
    public InventoryController(InventoryRepository inventory, ReservationService reservations) { this.inventory = inventory; this.reservations = reservations; }
    @GetMapping("/{productId}")
    public InventoryView get(@PathVariable Long productId) {
        return inventory.findById(productId).map(this::view).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory not found"));
    }
    @PostMapping("/reserve")
    public ResponseEntity<ReservationView> reserve(@RequestHeader("Idempotency-Key") @Pattern(regexp="[0-9a-fA-F-]{36}") String key,
                                                   @Valid @RequestBody QuantityRequest request) {
        ReservationService.Result result = reservations.reserve(key, request);
        if (result.failureStatus() != 0) throw new ResponseStatusException(HttpStatus.valueOf(result.failureStatus()), result.failureCode());
        ResponseEntity.BodyBuilder response = ResponseEntity.status(HttpStatus.CREATED);
        if (result.replayed()) response.header("Idempotent-Replayed", "true");
        return response.body(result.reservation());
    }
    @PostMapping("/release")
    public InventoryView release(@Valid @RequestBody QuantityRequest request) {
        if (!inventory.existsById(request.productId())) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory not found");
        if (inventory.releaseAtomically(request.productId(), request.quantity()) == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Reservation quantity is not available to release");
        return get(request.productId());
    }
    private InventoryView view(InventoryItem i) { return new InventoryView(i.getProductId(), i.getAvailableQty(), i.getReservedQty(), i.getVersion()); }
    public record QuantityRequest(@NotBlank @Size(max=80) String orderId, @NotNull Long productId, @Min(1) int quantity) {}
    public record InventoryView(Long productId, int availableQty, int reservedQty, long version) {}
    public record ReservationView(Long reservationId, String orderId, Long productId, int quantity, String status) {}
}
