package com.java.tms.report;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Lab 12, tasks 7-8: a generated PDF kept in the database. {@code (docType, entityId)} is unique, so there is at most
 * ONE document per business object; asking again returns these bytes instead of rendering a new file.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "stored_documents")
public class StoredDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "doc_type", nullable = false)
    private String docType;

    @Column(name = "entity_id", nullable = false)
    private Integer entityId;

    @Lob
    @Column(nullable = false)
    private byte[] content;

    @Column(nullable = false, length = 64)
    private String sha256;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "created_by", nullable = false)
    private String createdBy;
}
