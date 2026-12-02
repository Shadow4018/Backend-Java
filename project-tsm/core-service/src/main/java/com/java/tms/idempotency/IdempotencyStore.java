package com.java.tms.idempotency;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Lab 10: the database side of the idempotency keys (plain JDBC: five tiny statements, no entity needed).
 *
 * <p>Every method is deliberately NOT part of a larger transaction - each statement commits at once. That is what
 * lets a second, parallel request with the same key SEE the first one's {@code IN_PROGRESS} row.
 */
@Repository
public class IdempotencyStore {

    private final JdbcTemplate jdbc;

    public IdempotencyStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Atomically "takes" the key for the user. The UNIQUE (username, idempotency_key) constraint guarantees that of
     * two parallel requests exactly one INSERT succeeds.
     *
     * @return true if THIS caller now owns the key, false if the key already exists
     */
    public boolean tryClaim(String username, String key, String requestHash, Instant now) {
        try {
            jdbc.update("INSERT INTO idempotency_keys (username, idempotency_key, request_hash, status, created_at)"
                            + " VALUES (?, ?, ?, ?, ?)",
                    username, key, requestHash, IdempotencyRecord.IN_PROGRESS, Timestamp.from(now));
            return true;
        } catch (DuplicateKeyException ex) {
            return false;
        }
    }

    public Optional<IdempotencyRecord> find(String username, String key) {
        List<IdempotencyRecord> rows = jdbc.query(
                "SELECT request_hash, status, response_status, response_content_type, response_body"
                        + " FROM idempotency_keys WHERE username = ? AND idempotency_key = ?",
                (rs, i) -> new IdempotencyRecord(rs.getString("request_hash"), rs.getString("status"),
                        (Integer) rs.getObject("response_status"), rs.getString("response_content_type"),
                        rs.getString("response_body")),
                username, key);
        return rows.stream().findFirst();
    }

    public void complete(String username, String key, int responseStatus, String contentType, String body) {
        jdbc.update("UPDATE idempotency_keys SET status = ?, response_status = ?, response_content_type = ?,"
                        + " response_body = ? WHERE username = ? AND idempotency_key = ?",
                IdempotencyRecord.COMPLETED, responseStatus, contentType, body, username, key);
    }

    /** Forgets the key (a 5xx / a crash must not be remembered - the client has to be able to try again). */
    public void release(String username, String key) {
        jdbc.update("DELETE FROM idempotency_keys WHERE username = ? AND idempotency_key = ?", username, key);
    }

    /** Removes this one key if it is older than {@code cutoff} (an expired response is not replayed). */
    public void deleteIfExpired(String username, String key, Instant cutoff) {
        jdbc.update("DELETE FROM idempotency_keys WHERE username = ? AND idempotency_key = ? AND created_at < ?",
                username, key, Timestamp.from(cutoff));
    }

    /** Housekeeping for the scheduled purge. @return the number of removed rows */
    public int deleteOlderThan(Instant cutoff) {
        return jdbc.update("DELETE FROM idempotency_keys WHERE created_at < ?", Timestamp.from(cutoff));
    }
}
