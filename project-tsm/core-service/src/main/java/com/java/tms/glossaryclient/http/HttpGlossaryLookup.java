package com.java.tms.glossaryclient.http;

import com.java.tms.glossaryclient.GlossaryLookup;
import com.java.tms.glossaryclient.GlossaryTermInfo;
import com.java.tms.glossaryclient.GlossaryTermNotFoundException;
import com.java.tms.glossaryclient.GlossaryTransientException;
import com.java.tms.glossaryclient.GlossaryUnavailableException;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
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
        } catch (ResourceAccessException | HttpServerErrorException ex) {
            // Lab 10: connection refused / timeout / 5xx MAY be temporary -> the retryable subtype
            throw new GlossaryTransientException("Glossary service is unavailable (HTTP): " + ex.getMessage(), ex);
        } catch (RestClientException ex) {
            // other 4xx, unreadable body... - repeating the call would not help
            throw new GlossaryUnavailableException("Glossary service is unavailable (HTTP): " + ex.getMessage(), ex);
        }
        if (result == null) {
            throw new GlossaryUnavailableException("Glossary service returned an empty HTTP response");
        }
        return result;
    }
}
