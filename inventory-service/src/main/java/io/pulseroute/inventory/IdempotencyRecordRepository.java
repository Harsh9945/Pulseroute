package io.pulseroute.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.Instant;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, String> {
    @Modifying @Transactional(propagation=Propagation.REQUIRES_NEW)
    @Query(value="delete from idempotency_records where expires_at <= now()", nativeQuery=true)
    int deleteExpired();
    @Modifying @Transactional(propagation=Propagation.REQUIRES_NEW)
    @Query(value="insert into idempotency_records (idempotency_key, request_hash, state, expires_at) values (:key, :hash, 'PROCESSING', :expiresAt) on conflict (idempotency_key) do nothing", nativeQuery=true)
    int claim(@Param("key") String key, @Param("hash") String hash, @Param("expiresAt") Instant expiresAt);
}
