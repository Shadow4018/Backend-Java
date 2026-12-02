package com.java.tms.glossaryclient.http;

import com.java.tms.glossaryclient.GlossaryCatalog;
import com.java.tms.glossaryclient.GlossaryClientBeans;
import com.java.tms.glossaryclient.GlossaryClientProperties;
import com.java.tms.glossaryclient.GlossaryLookup;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * Lab 9: active ONLY when {@code app.glossary-client.adapter=http}. Builds the declarative client with
 * the connect and read timeouts taken from the configuration.
 */
@Configuration
@ConditionalOnProperty(prefix = "app.glossary-client", name = "adapter", havingValue = "http")
public class HttpGlossaryClientConfig {

    @Bean
    public GlossaryHttpApi glossaryHttpApi(GlossaryClientProperties properties) {
        GlossaryClientProperties.Http http = properties.getHttp();

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(http.getConnectTimeout()); // connection establishment
        requestFactory.setReadTimeout(http.getReadTimeout());       // waiting for the data

        RestClient restClient = RestClient.builder()
                .baseUrl(http.getBaseUrl())
                .requestFactory(requestFactory)
                .build();

        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(GlossaryHttpApi.class);
    }

    @Bean(name = GlossaryClientBeans.LOOKUP_ADAPTER, autowireCandidate = false)
    public GlossaryLookup glossaryLookupAdapter(GlossaryHttpApi api) {
        return new HttpGlossaryLookup(api);
    }

    @Bean(name = GlossaryClientBeans.CATALOG_ADAPTER, autowireCandidate = false)
    public GlossaryCatalog glossaryCatalogAdapter(GlossaryHttpApi api) {
        return new HttpGlossaryCatalog(api);
    }
}
