package com.java.tms.glossary.repository;

import com.java.tms.glossary.model.GlossaryTerm;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GlossaryTermRepository extends JpaRepository<GlossaryTerm, Integer> {

    /** Lab 9: lookup by the term itself, ignoring case ("sinner" finds "Sinner"). */
    Optional<GlossaryTerm> findFirstByTermIgnoreCaseOrderByIdAsc(String term);
}
