package com.java.tms.glossaryclient.http;

import com.java.tms.glossaryclient.GlossaryCatalog;
import com.java.tms.glossaryclient.GlossaryTermInfo;
import com.java.tms.glossaryclient.GlossaryTransientException;
import com.java.tms.glossaryclient.GlossaryUnavailableException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

import java.util.List;

/** Lab 9: REST adapter of {@link GlossaryCatalog}. Every REST failure becomes {@link GlossaryUnavailableException}. */
public class HttpGlossaryCatalog implements GlossaryCatalog {

    private final GlossaryHttpApi api;

    public HttpGlossaryCatalog(GlossaryHttpApi api) {
        this.api = api;
    }

    @Override
    public List<GlossaryTermInfo> listAll() {
        List<GlossaryTermInfo> result;
        try {
            result = api.listAll();
        } catch (ResourceAccessException | HttpServerErrorException ex) {
            // Lab 10: connection refused / timeout / 5xx MAY be temporary -> the retryable subtype
            throw new GlossaryTransientException("Glossary service is unavailable (HTTP): " + ex.getMessage(), ex);
        } catch (RestClientException ex) {
            throw new GlossaryUnavailableException("Glossary service is unavailable (HTTP): " + ex.getMessage(), ex);
        }
        if (result == null) {
            throw new GlossaryUnavailableException("Glossary service returned an empty HTTP response");
        }
        return result;
    }
}
