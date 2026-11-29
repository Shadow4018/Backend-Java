package com.java.tms.glossary.service;

import com.java.tms.glossary.aop.Cached;
import com.java.tms.glossary.dto.GlossaryTermCreateRequest;
import com.java.tms.glossary.dto.GlossaryTermResponse;
import com.java.tms.glossary.mapper.GlossaryTermMapper;
import com.java.tms.glossary.exception.GlossaryTermNotFoundException;
import com.java.tms.glossary.model.GlossaryTerm;
import com.java.tms.glossary.repository.GlossaryTermRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GlossaryTermService {

    private final GlossaryTermRepository glossaryTermRepository;
    private final GlossaryTermMapper glossaryTermMapper;

    @Transactional
    public GlossaryTermResponse create(GlossaryTermCreateRequest request) {
        GlossaryTerm term = glossaryTermMapper.toEntity(request);
        return glossaryTermMapper.toResponse(glossaryTermRepository.save(term));
    }

    // The glossary rarely changes within a short window, so a short-TTL cache (AOP, not
    // production cache-invalidation) is a reasonable demo use for a read-heavy listing.
    @Cached(ttlMs = 30_000)
    @Transactional(readOnly = true)
    public List<GlossaryTermResponse> listAll() {
        return glossaryTermRepository.findAll().stream()
                .map(glossaryTermMapper::toResponse)
                .toList();
    }

    /**
     * Lab 9: the single lookup used by BOTH the REST endpoint and the gRPC method, so the two
     * transports can never disagree about what a term is.
     *
     * @throws IllegalArgumentException      if {@code term} is blank
     * @throws GlossaryTermNotFoundException if the glossary does not contain it
     */
    @Transactional(readOnly = true)
    public GlossaryTermResponse findByTerm(String term) {
        if (term == null || term.isBlank()) {
            throw new IllegalArgumentException("term must not be blank");
        }
        return glossaryTermRepository.findFirstByTermIgnoreCaseOrderByIdAsc(term.trim())
                .map(glossaryTermMapper::toResponse)
                .orElseThrow(() -> new GlossaryTermNotFoundException(term.trim()));
    }

    @Transactional
    public GlossaryTermResponse update(Integer id, GlossaryTermCreateRequest request) {
        GlossaryTerm term = findOrThrow(id);
        glossaryTermMapper.updateEntity(request, term);
        return glossaryTermMapper.toResponse(glossaryTermRepository.save(term));
    }

    @Transactional
    public void delete(Integer id) {
        glossaryTermRepository.delete(findOrThrow(id));
    }

    private GlossaryTerm findOrThrow(Integer id) {
        return glossaryTermRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("GlossaryTerm not found: " + id));
    }
}
