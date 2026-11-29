package com.java.tms.glossaryclient.http;

import com.java.tms.glossaryclient.GlossaryLookup;
import com.java.tms.glossaryclient.GlossaryTermInfo;
import com.java.tms.glossaryclient.GlossaryTermNotFoundException;
import com.java.tms.glossaryclient.GlossaryUnavailableException;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

/**
 * Lab 9: REST adapter of {@link GlossaryLookup}. It is the border where REST errors become the
 * application's own exceptions: 404 -> not found; connection error, timeout, 5xx, any other status -> unavailable.
 */
public class HttpGlossaryLookup implements GlossaryLookup {

    private final GlossaryHttpApi api;

    public HttpGlossaryLookup(GlossaryHttpApi api) {
        this.api = api;
    }

    @Override
    public GlossaryTermInfo findByTerm(String term) {
        GlossaryTermInfo result;
        try {
            result = api.findByTerm(term);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new GlossaryTermNotFoundException(term);
        } catch (RestClientException ex) {
            // ResourceAccessException (refused / timeout), HttpServerErrorException (5xx), other 4xx, bad body...
            throw new GlossaryUnavailableException("Glossary service is unavailable (HTTP): " + ex.getMessage(), ex);
        }
        if (result == null) {
            throw new GlossaryUnavailableException("Glossary service returned an empty HTTP response");
        }
        return result;
    }
}
