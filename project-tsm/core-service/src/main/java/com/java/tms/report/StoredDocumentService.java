package com.java.tms.report;

import com.java.tms.audit.AuditorResolver;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Lab 12, tasks 7-8: "get the stored document, or generate and store it - exactly once".
 *
 * <ol>
 *     <li>there is a stored document for {@code (docType, entityId)} -> return it, generate NOTHING;</li>
 *     <li>otherwise run the generator; if it throws, nothing is stored (no broken document is ever kept);</li>
 *     <li>two requests may arrive at the same moment and both generate; the UNIQUE constraint lets only one INSERT
 *         win, the loser reads the winner's document - so everybody receives the same bytes.</li>
 * </ol>
 * The method is deliberately not {@code @Transactional}: a PDF is rendered outside of any database transaction.
 */
@Service
public class StoredDocumentService {

    private final StoredDocumentRepository repository;

    public StoredDocumentService(StoredDocumentRepository repository) {
        this.repository = repository;
    }

    /** @param created {@code true} if this call generated the document, {@code false} if it was already stored */
    public record Result(StoredDocument document, boolean created) {
    }

    public Result getOrCreate(String docType, Integer entityId, Supplier<byte[]> generator) {
        Optional<StoredDocument> existing = repository.findByDocTypeAndEntityId(docType, entityId);
        if (existing.isPresent()) {
            return new Result(existing.get(), false);
        }

        byte[] pdf = generator.get();

        StoredDocument document = new StoredDocument();
        document.setDocType(docType);
        document.setEntityId(entityId);
        document.setContent(pdf);
        document.setSha256(sha256(pdf));
        document.setCreatedAt(LocalDateTime.now());
        document.setCreatedBy(AuditorResolver.currentAuditor());
        try {
            return new Result(repository.saveAndFlush(document), true);
        } catch (DataIntegrityViolationException raced) {
            return new Result(repository.findByDocTypeAndEntityId(docType, entityId).orElseThrow(() -> raced), false);
        }
    }

    static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
