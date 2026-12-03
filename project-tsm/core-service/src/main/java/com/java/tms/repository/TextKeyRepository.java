package com.java.tms.repository;

import com.java.tms.domain.model.TextKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TextKeyRepository extends JpaRepository<TextKey, Integer> {
    List<TextKey> findByProjectIdOrderByIdAsc(Integer projectId);

    /** Lab 11: the import looks the key up by (project, key name) to decide: create, update or filter. */
    Optional<TextKey> findFirstByProjectIdAndKeyName(Integer projectId, String keyName);
}
