package io.pulseroute.inventory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
class InventoryReservePostgresIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("inventory_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("eureka.client.enabled", () -> false);
        registry.add("spring.cloud.discovery.enabled", () -> false);
        registry.add("spring.flyway.enabled", () -> false);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @Autowired InventoryRepository inventory;
    @Autowired ReservationRepository reservations;
    @Autowired IdempotencyRecordRepository idempotency;
    @Autowired ReservationService reservationService;

    @BeforeEach
    @Transactional
    void seedInventory() {
        reservations.deleteAll();
        idempotency.deleteAll();
        inventory.deleteAll();
        InventoryItem item = new InventoryItem();
        org.springframework.test.util.ReflectionTestUtils.setField(item, "productId", 7001L);
        org.springframework.test.util.ReflectionTestUtils.setField(item, "availableQty", 5);
        inventory.saveAndFlush(item);
    }

    @Test
    void reservesStockAndReplaysSameRequestAgainstPostgres() {
        String key = "5d0c8b33-79fc-4cda-8ea7-87798a6fb654";
        var request = new InventoryController.QuantityRequest("integration-order-1", 7001L, 2);

        var first = reservationService.reserve(key, request);
        var replay = reservationService.reserve(key, request);
        var persistedInventory = inventory.findById(7001L).orElseThrow();

        assertThat(first.failureStatus()).isZero();
        assertThat(first.replayed()).isFalse();
        assertThat(first.reservation()).isNotNull();
        assertThat(first.reservation().status()).isEqualTo("RESERVED");
        assertThat(replay.failureStatus()).isZero();
        assertThat(replay.replayed()).isTrue();
        assertThat(replay.reservation().reservationId()).isEqualTo(first.reservation().reservationId());
        assertThat(persistedInventory.getAvailableQty()).isEqualTo(3);
        assertThat(persistedInventory.getReservedQty()).isEqualTo(2);
        assertThat(reservations.count()).isEqualTo(1);
    }
}
