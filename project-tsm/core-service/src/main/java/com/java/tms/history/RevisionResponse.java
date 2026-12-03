package com.java.tms.history;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Lab 11, task 5: one version of an entity.
 *
 * @param revision   revision number (audit_revision.id)
 * @param changedAt  when the revision was made
 * @param changedBy  who made it (a user, "import-job" or "system")
 * @param type       ADD, MOD or DEL
 * @param snapshot   the field values of that version ({@code null} for DEL)
 */
public record RevisionResponse(int revision, LocalDateTime changedAt, String changedBy, String type,
                               Map<String, Object> snapshot) {
}
