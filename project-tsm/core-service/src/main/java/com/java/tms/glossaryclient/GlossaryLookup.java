package com.java.tms.glossaryclient;

/**
 * Lab 9, PORT 1: "give me ONE glossary term". The rest of the application depends only on this
 * interface; whether the answer comes over REST or gRPC is decided by configuration (two adapters).
 */
public interface GlossaryLookup {

    /**
     * @throws GlossaryTermNotFoundException if the glossary does not contain the term
     * @throws GlossaryUnavailableException  if the glossary service could not answer (connection refused,
     *                                       timeout/deadline exceeded, any 5xx or any status other than "not found")
     */
    GlossaryTermInfo findByTerm(String term);
}
