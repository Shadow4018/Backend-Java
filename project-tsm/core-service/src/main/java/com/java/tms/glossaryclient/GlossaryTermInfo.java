package com.java.tms.glossaryclient;

/**
 * Lab 9: a glossary term as core-service sees it. A transport-neutral value: neither the JSON of the
 * REST adapter nor the protobuf of the gRPC adapter leaks past the adapters.
 */
public record GlossaryTermInfo(Integer id, String term, String translation, String description) {
}
