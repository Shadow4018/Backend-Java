package com.java.tms.glossaryclient;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.java.tms.glossaryclient.http.GlossaryHttpApi;
import com.java.tms.glossaryclient.http.HttpGlossaryClientConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Lab 9, the REST adapters against a fake glossary (WireMock): the declarative client works, the timeouts are
 * honoured, and every kind of failure arrives as the application's own exception.
 */
class HttpGlossaryClientTest {

    @RegisterExtension
    static WireMockExtension glossary = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private static final String SINNER_JSON =
            "{\"id\":1,\"term\":\"Sinner\",\"translation\":\"Грішник\",\"description\":\"Головні герої гри\"}";

    private GlossaryLookup lookup;
    private GlossaryCatalog catalog;

    @BeforeEach
    void buildClientsPointingAtWireMock() {
        buildClients("http://localhost:" + glossary.getPort(), Duration.ofMillis(500), Duration.ofMillis(400));
    }

    private void buildClients(String baseUrl, Duration connectTimeout, Duration readTimeout) {
        GlossaryClientProperties properties = new GlossaryClientProperties();
        properties.getHttp().setBaseUrl(baseUrl);
        properties.getHttp().setConnectTimeout(connectTimeout);
        properties.getHttp().setReadTimeout(readTimeout);

        HttpGlossaryClientConfig config = new HttpGlossaryClientConfig();
        GlossaryHttpApi api = config.glossaryHttpApi(properties);
        lookup = config.glossaryLookupAdapter(api);
        catalog = config.glossaryCatalogAdapter(api);
    }

    @Test
    void findByTerm_knownTerm_returnsTheTerm() {
        glossary.stubFor(get(urlPathEqualTo("/api/glossary/by-term"))
                .withQueryParam("term", equalTo("Sinner"))
                .willReturn(okJson(SINNER_JSON)));

        GlossaryTermInfo term = lookup.findByTerm("Sinner");

        assertThat(term).isEqualTo(new GlossaryTermInfo(1, "Sinner", "Грішник", "Головні герої гри"));
    }

    @Test
    void findByTerm_http404_becomesGlossaryTermNotFoundException() {
        glossary.stubFor(get(urlPathEqualTo("/api/glossary/by-term")).willReturn(aResponse().withStatus(404)));

        assertThatThrownBy(() -> lookup.findByTerm("nope")).isInstanceOf(GlossaryTermNotFoundException.class);
    }

    @Test
    void findByTerm_anyOtherStatus_becomesGlossaryUnavailableException() {
        for (int status : new int[]{500, 502, 503, 400, 401}) {
            glossary.stubFor(get(urlPathEqualTo("/api/glossary/by-term")).willReturn(aResponse().withStatus(status)));

            assertThatThrownBy(() -> lookup.findByTerm("x"))
                    .as("HTTP %d", status)
                    .isInstanceOf(GlossaryUnavailableException.class);
        }
    }

    @Test
    void findByTerm_serverSlowerThanTheReadTimeout_failsFastAsUnavailable() {
        glossary.stubFor(get(urlPathEqualTo("/api/glossary/by-term"))
                .willReturn(okJson(SINNER_JSON).withFixedDelay(3000)));

        long started = System.nanoTime();
        assertThatThrownBy(() -> lookup.findByTerm("Sinner")).isInstanceOf(GlossaryUnavailableException.class);
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;

        // read timeout is 400 ms: we gave up long before the 3 s the server needed
        assertThat(elapsedMs).isLessThan(2500);
    }

    @Test
    void findByTerm_nobodyListening_becomesGlossaryUnavailableException() throws IOException {
        buildClients("http://localhost:" + unusedPort(), Duration.ofMillis(500), Duration.ofMillis(400));

        assertThatThrownBy(() -> lookup.findByTerm("Sinner")).isInstanceOf(GlossaryUnavailableException.class);
    }

    @Test
    void listAll_returnsAllTerms() {
        glossary.stubFor(get(urlPathEqualTo("/api/glossary")).willReturn(okJson("[" + SINNER_JSON + "]")));

        List<GlossaryTermInfo> terms = catalog.listAll();

        assertThat(terms).extracting(GlossaryTermInfo::term).containsExactly("Sinner");
    }

    @Test
    void listAll_serverError_becomesGlossaryUnavailableException() {
        glossary.stubFor(get(urlPathEqualTo("/api/glossary")).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> catalog.listAll()).isInstanceOf(GlossaryUnavailableException.class);
    }

    @Test
    void listAll_unparsableBody_becomesGlossaryUnavailableException() {
        glossary.stubFor(get(urlPathEqualTo("/api/glossary")).willReturn(okJson("this is not json")));

        assertThatThrownBy(() -> catalog.listAll()).isInstanceOf(GlossaryUnavailableException.class);
    }

    private static int unusedPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort(); // released again, so nothing listens there
        }
    }
}
