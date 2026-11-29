package com.java.tms.glossaryclient;

import java.util.List;

/** Lab 9, PORT 2: "give me ALL glossary terms" (one call instead of one call per term). */
public interface GlossaryCatalog {

    /** @throws GlossaryUnavailableException if the glossary service could not answer */
    List<GlossaryTermInfo> listAll();
}
