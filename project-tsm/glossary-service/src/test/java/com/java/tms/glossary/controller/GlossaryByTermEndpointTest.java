package com.java.tms.glossary.controller;

import com.java.tms.glossary.model.GlossaryTerm;
import com.java.tms.glossary.repository.GlossaryTermRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Lab 9, REST side of the lookup: 200 with the term, 404 if the glossary does not have it. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GlossaryByTermEndpointTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private GlossaryTermRepository repository;

    @BeforeEach
    void seed() {
        GlossaryTerm term = new GlossaryTerm();
        term.setTerm("Sinner");
        term.setTranslation("Грішник");
        term.setDescription("Головні герої гри");
        repository.save(term);
    }

    @Test
    void knownTerm_isFoundIgnoringCase_withoutAToken() throws Exception {
        mockMvc.perform(get("/api/glossary/by-term").param("term", "sinner"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.term").value("Sinner"))
                .andExpect(jsonPath("$.translation").value("Грішник"));
    }

    @Test
    void unknownTerm_is404WithTheSharedErrorBody() throws Exception {
        mockMvc.perform(get("/api/glossary/by-term").param("term", "nothing-like-this"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("GlossaryTermNotFoundException"));
    }

    @Test
    void blankTerm_is400() throws Exception {
        mockMvc.perform(get("/api/glossary/by-term").param("term", "  "))
                .andExpect(status().isBadRequest());
    }
}
