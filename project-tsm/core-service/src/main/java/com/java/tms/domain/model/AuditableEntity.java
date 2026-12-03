package com.java.tms.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * Lab 11, task 1: audit fields shared by {@link Project}, {@link TextKey} and {@link Translation}.
 * They are filled by Spring Data auditing ({@link AuditingEntityListener}) with the values from
 * {@code SecurityAuditorAware}; application code never sets them by hand.
 *
 * <p>The class is {@code @Audited} so the author/creation data also appears in the history rows, except
 * {@link #updatedAt} (task 4.1, see the comment on the field).
 */
@Getter
@Setter
@MappedSuperclass
@Audited
@EntityListeners(AuditingEntityListener.class)
public abstract class AuditableEntity {

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @CreatedBy
    @Column(name = "created_by", nullable = false, updatable = false)
    private String createdBy;

    /**
     * Task 4.1 - deliberately NOT audited. It changes on every single save, so it would make every history row
     * "different" and add noise; and it carries no information the history does not already have: the exact moment
     * of each version is the revision time in {@code audit_revision}. ({@code updatedBy} stays audited:
     * it is cheap and handy when reading the history.)
     */
    @NotAudited
    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @LastModifiedBy
    @Column(name = "updated_by", nullable = false)
    private String updatedBy;
}
