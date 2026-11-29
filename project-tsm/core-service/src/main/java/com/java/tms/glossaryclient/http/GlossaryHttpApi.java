package com.java.tms.glossaryclient.http;

import com.java.tms.glossaryclient.GlossaryTermInfo;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.util.List;

/**
 * Lab 9, task 1: the DECLARATIVE HTTP client (Spring "HTTP Interface"). Only the contract is written
 * here - methods annotated with the HTTP verb and path; Spring generates the implementation at runtime
 * ({@code HttpServiceProxyFactory}). Used by the HTTP adapters only.
 */
@HttpExchange(accept = "application/json")
public interface GlossaryHttpApi {

    @GetExchange("/api/glossary/by-term")
    GlossaryTermInfo findByTerm(@RequestParam("term") String term);

    @GetExchange("/api/glossary")
    List<GlossaryTermInfo> listAll();
}
