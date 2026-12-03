package com.java.tms.audit;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

/**
 * Lab 11, task 4: one row = one database transaction that changed audited entities (a "revision").
 * Besides the standard number and time it stores WHO made the change ({@link #username}).
 * Every row of the {@code *_aud} tables points to a revision through the {@code rev} column.
 */
@Entity
@Getter
@Setter
@Table(name = "audit_revision")
@RevisionEntity(AuditRevisionListener.class)
public class AuditRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @RevisionNumber
    private Integer id;

    /** Moment of the revision, epoch milliseconds (filled by Envers). */
    @RevisionTimestamp
    @Column(name = "revision_time", nullable = false)
    private long timestamp;

    @Column(nullable = false)
    private String username;
}
