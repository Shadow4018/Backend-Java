package com.java.tms.glossaryclient;

/**
 * Lab 10: names of the two ADAPTER beans (REST or gRPC). They are registered with {@code autowireCandidate = false},
 * so the ONLY beans of the port types that the rest of the application can inject are the resilient decorators
 * ({@link ResilientGlossaryLookup}, {@link ResilientGlossaryCatalog}); each decorator fetches its adapter by this name.
 */
public final class GlossaryClientBeans {

    public static final String LOOKUP_ADAPTER = "glossaryLookupAdapter";
    public static final String CATALOG_ADAPTER = "glossaryCatalogAdapter";

    private GlossaryClientBeans() {
    }
}
