package com.java.tms.history;

import com.java.tms.audit.AuditRevision;
import com.java.tms.domain.model.Project;
import com.java.tms.domain.model.TextKey;
import com.java.tms.domain.model.Translation;
import com.java.tms.exception.ResourceNotFoundException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.hibernate.proxy.HibernateProxy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lab 11, task 5: reads the Envers history ({@code *_aud} tables) of one entity, oldest revision first.
 */
@Service
public class AuditHistoryService {

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(readOnly = true)
    public List<RevisionResponse> history(String entityName, Integer id) {
        Class<?> type = switch (entityName) {
            case "projects" -> Project.class;
            case "text-keys" -> TextKey.class;
            case "translations" -> Translation.class;
            default -> throw new IllegalArgumentException(
                    "Unknown entity '" + entityName + "'. Use: projects, text-keys, translations");
        };

        AuditReader reader = AuditReaderFactory.get(entityManager);
        List<?> rows = reader.createQuery()
                .forRevisionsOfEntity(type, false, true)
                .add(AuditEntity.id().eq(id))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();

        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("No history for " + entityName + " with id " + id);
        }

        return rows.stream().map(row -> {
            Object[] parts = (Object[]) row;
            AuditRevision revision = (AuditRevision) parts[1];
            RevisionType revisionType = (RevisionType) parts[2];
            return new RevisionResponse(
                    revision.getId(),
                    LocalDateTime.ofInstant(Instant.ofEpochMilli(revision.getTimestamp()), ZoneId.systemDefault()),
                    revision.getUsername(),
                    revisionType.name(),
                    revisionType == RevisionType.DEL ? null : snapshot(parts[0]));
        }).toList();
    }

    private static Map<String, Object> snapshot(Object entity) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (entity instanceof Project p) {
            map.put("name", p.getName());
            map.put("description", p.getDescription());
            map.put("sourceLanguage", p.getSourceLanguage());
            map.put("targetLanguage", p.getTargetLanguage());
            map.put("status", p.getStatus());
        } else if (entity instanceof TextKey k) {
            map.put("keyName", k.getKeyName());
            map.put("sourceText", k.getSourceText());
            map.put("contextNote", k.getContextNote());
            map.put("projectId", idOf(k.getProject()));
        } else if (entity instanceof Translation t) {
            map.put("textKeyId", idOf(t.getTextKey()));
            map.put("languageCode", t.getLanguageCode());
            map.put("translatedText", t.getTranslatedText());
            map.put("translatorName", t.getTranslatorName());
            map.put("status", t.getStatus());
            map.put("comment", t.getComment());
        }
        com.java.tms.domain.model.AuditableEntity a = (com.java.tms.domain.model.AuditableEntity) entity;
        map.put("createdAt", a.getCreatedAt());
        map.put("createdBy", a.getCreatedBy());
        map.put("updatedBy", a.getUpdatedBy());
        return map;
    }

    /** The id of a (possibly lazy) reference without loading it - the referenced row may be gone by now. */
    private static Integer idOf(Object reference) {
        if (reference == null) {
            return null;
        }
        if (reference instanceof HibernateProxy proxy) {
            return (Integer) proxy.getHibernateLazyInitializer().getIdentifier();
        }
        if (reference instanceof Project p) {
            return p.getId();
        }
        if (reference instanceof TextKey k) {
            return k.getId();
        }
        return null;
    }
}
