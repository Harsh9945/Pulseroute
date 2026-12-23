package io.pulseroute.inventory;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReservationServiceIdempotencyTest {
    private static final String KEY = "123e4567-e89b-12d3-a456-426614174000";

    @Test
    void processingDuplicateIsReportedAsConflictWithoutTouchingStock() throws Exception {
        var idempotency = mock(IdempotencyRecordRepository.class);
        var inventory = mock(InventoryRepository.class);
        var reservations = mock(ReservationRepository.class);
        var request = new InventoryController.QuantityRequest("order-1", 42L, 2);
        var existing = new IdempotencyRecord(KEY, hash(request), Instant.now().plusSeconds(3600));
        when(idempotency.claim(eq(KEY), eq(hash(request)), any())).thenReturn(0);
        when(idempotency.findById(KEY)).thenReturn(Optional.of(existing));

        var result = new ReservationService(idempotency, inventory, reservations).reserve(KEY, request);

        assertEquals(409, result.failureStatus());
        assertEquals("REQUEST_IN_PROGRESS", result.failureCode());
        verify(inventory, never()).reserveAtomically(anyLong(), anyInt());
        verify(reservations, never()).saveAndFlush(any());
    }

    @Test
    void reusingKeyForDifferentPayloadIsRejected() throws Exception {
        var idempotency = mock(IdempotencyRecordRepository.class);
        var inventory = mock(InventoryRepository.class);
        var reservations = mock(ReservationRepository.class);
        var original = new InventoryController.QuantityRequest("order-1", 42L, 2);
        var changed = new InventoryController.QuantityRequest("order-1", 42L, 3);
        var existing = new IdempotencyRecord(KEY, hash(original), Instant.now().plusSeconds(3600));
        when(idempotency.claim(eq(KEY), eq(hash(changed)), any())).thenReturn(0);
        when(idempotency.findById(KEY)).thenReturn(Optional.of(existing));

        var result = new ReservationService(idempotency, inventory, reservations).reserve(KEY, changed);

        assertEquals(422, result.failureStatus());
        assertEquals("IDEMPOTENCY_KEY_REUSED", result.failureCode());
        verify(inventory, never()).reserveAtomically(anyLong(), anyInt());
        verify(reservations, never()).saveAndFlush(any());
    }

    private static String hash(InventoryController.QuantityRequest request) throws Exception {
        String body = request.orderId() + "\n" + request.productId() + "\n" + request.quantity();
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8)));
    }
}
