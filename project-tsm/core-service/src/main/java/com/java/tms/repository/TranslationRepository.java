package com.java.tms.repository;

import com.java.tms.domain.dto.ProjectPendingCount;
import com.java.tms.domain.enums.TranslationStatus;
import com.java.tms.domain.model.Translation;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TranslationRepository extends JpaRepository<Translation, Integer> {
    List<Translation> findByTextKeyIdOrderByIdAsc(Integer textKeyId);

    /** Lab 9: the translation together with its text key (fetched eagerly, so no open session is needed later). */
    @Query("select t from Translation t join fetch t.textKey where t.id = :id")
    java.util.Optional<Translation> findWithTextKeyById(@Param("id") Integer id);

    /** Lab 12: all translations of a project with their text keys in ONE query (the client document). */
    @Query("select t from Translation t join fetch t.textKey k where k.project.id = :projectId order by t.id")
    List<Translation> findAllByProjectId(@Param("projectId") Integer projectId);

    /** Lab 12: rows of the admin list report, read straight into DTOs (no entities, no lazy loading). */
    @Query("select new com.java.tms.report.TranslationReportRow(t.id, p.name, k.keyName, t.languageCode, "
            + "t.translatorName, t.status, t.updatedAt) "
            + "from Translation t join t.textKey k join k.project p order by p.name, k.keyName, t.id")
    List<com.java.tms.report.TranslationReportRow> findReportRows();

    /** Lab 6: oldest translations with the given status, capped by {@code pageable} (batch size). */
    List<Translation> findByStatusOrderByIdAsc(TranslationStatus status, Pageable pageable);

    /** Lab 6: per-project number of translations in the given status (read-only report). */
    @Query("select new com.java.tms.domain.dto.ProjectPendingCount(p.id, p.name, count(t)) "
            + "from Translation t join t.textKey k join k.project p "
            + "where t.status = :status group by p.id, p.name order by p.id")
    List<ProjectPendingCount> countByProjectForStatus(@Param("status") TranslationStatus status);
}
