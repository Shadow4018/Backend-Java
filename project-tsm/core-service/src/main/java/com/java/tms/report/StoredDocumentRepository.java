package com.java.tms.report;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StoredDocumentRepository extends JpaRepository<StoredDocument, Long> {

    Optional<StoredDocument> findByDocTypeAndEntityId(String docType, Integer entityId);
}
