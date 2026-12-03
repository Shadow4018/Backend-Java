package com.java.tms.importer;

import com.java.tms.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Lab 11, task 12: path traversal protection. */
class ImportFileResolverTest {

    @TempDir
    Path dir;

    ImportFileResolver resolver;

    @BeforeEach
    void setUp() throws IOException {
        ImportProperties properties = new ImportProperties();
        properties.setDirectory(dir.toString());
        resolver = new ImportFileResolver(properties);
        Files.writeString(dir.resolve("ok.csv"), "projectName,keyName,sourceText,contextNote\n");
    }

    @Test
    void plainExistingName_resolves() throws IOException {
        assertThat(resolver.resolve("ok.csv")).isEqualTo(dir.resolve("ok.csv").toRealPath());
    }

    @ParameterizedTest
    @ValueSource(strings = {"../ok.csv", "..\\ok.csv", "/etc/passwd", "C:\\temp\\ok.csv", "sub/ok.csv", "..", "ok.csv/../ok.csv",
            "ok.txt", "ok", ".csv", "%2e%2e%2fok.csv", "ok.csv\0.png", ""})
    void dangerousNames_areRejected(String name) {
        assertThatThrownBy(() -> resolver.resolve(name)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nullName_isRejected() {
        assertThatThrownBy(() -> resolver.resolve(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void missingFile_is404() {
        assertThatThrownBy(() -> resolver.resolve("missing.csv")).isInstanceOf(ResourceNotFoundException.class);
    }
}
