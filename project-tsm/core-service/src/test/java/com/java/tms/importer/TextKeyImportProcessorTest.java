package com.java.tms.importer;

import com.java.tms.domain.model.Project;
import com.java.tms.domain.model.TextKey;
import com.java.tms.repository.ProjectRepository;
import com.java.tms.repository.TextKeyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Lab 11, task 7-8: new / changed / unchanged(null) / invalid. */
class TextKeyImportProcessorTest {

    ProjectRepository projects = mock(ProjectRepository.class);
    TextKeyRepository keys = mock(TextKeyRepository.class);
    TextKeyImportProcessor processor;
    Project project = new Project();

    @BeforeEach
    void setUp() {
        project.setId(7);
        project.setName("P");
        when(projects.findByName("P")).thenReturn(Optional.of(project));
        when(projects.getReferenceById(7)).thenReturn(project);
        when(keys.findFirstByProjectIdAndKeyName(anyInt(), anyString())).thenReturn(Optional.empty());
        processor = new TextKeyImportProcessor(projects, keys);
    }

    private static TextKeyRow row(long line, String project, String key, String text, String note) {
        return new TextKeyRow(line, project, key, text, note);
    }

    @Test
    void newKey_isCreated() {
        TextKey result = processor.process(row(2, "P", "a.b", "Hello", "note"));
        assertThat(result.getId()).isNull();
        assertThat(result.getKeyName()).isEqualTo("a.b");
        assertThat(result.getSourceText()).isEqualTo("Hello");
        assertThat(result.getContextNote()).isEqualTo("note");
        assertThat(result.getProject()).isSameAs(project);
    }

    @Test
    void changedKey_isUpdated() {
        TextKey existing = new TextKey();
        existing.setId(1);
        existing.setKeyName("a.b");
        existing.setSourceText("Old");
        when(keys.findFirstByProjectIdAndKeyName(7, "a.b")).thenReturn(Optional.of(existing));

        TextKey result = processor.process(row(2, "P", "a.b", "New", ""));
        assertThat(result).isSameAs(existing);
        assertThat(result.getSourceText()).isEqualTo("New");
    }

    @Test
    void unchangedKey_isFiltered() {
        TextKey existing = new TextKey();
        existing.setSourceText("Same");
        existing.setContextNote("ctx");
        when(keys.findFirstByProjectIdAndKeyName(7, "a.b")).thenReturn(Optional.of(existing));

        assertThat(processor.process(row(2, "P", "a.b", "Same", "ctx"))).isNull();
    }

    @Test
    void emptyNoteEqualsMissingNote() {
        TextKey existing = new TextKey();
        existing.setSourceText("Same");
        existing.setContextNote(null);
        when(keys.findFirstByProjectIdAndKeyName(7, "a.b")).thenReturn(Optional.of(existing));

        assertThat(processor.process(row(2, "P", "a.b", "Same", ""))).isNull();
    }

    @Test
    void invalidRows_carryLineAndReason() {
        assertInvalid(row(3, "", "k", "t", ""), 3, "projectName");
        assertInvalid(row(4, "P", "", "t", ""), 4, "keyName is empty");
        assertInvalid(row(5, "P", "bad key", "t", ""), 5, "may contain only");
        assertInvalid(row(6, "P", "k", " ", ""), 6, "sourceText");
        assertInvalid(row(7, "Nope", "k", "t", ""), 7, "does not exist");
        assertInvalid(row(8, "P", "k", "x".repeat(5001), ""), 8, "longer than");
    }

    @Test
    void duplicateInTheSameFile_isInvalid_butReprocessingTheSameRowIsNot() {
        TextKeyRow first = row(2, "P", "dup", "one", "");
        processor.process(first);
        processor.process(first); // Spring Batch may re-process a chunk: same row, same line -> still fine
        assertInvalid(row(9, "P", "dup", "two", ""), 9, "duplicate");
    }

    @Test
    void projectIsLookedUpOnce() {
        processor.process(row(2, "P", "a", "x", ""));
        processor.process(row(3, "P", "b", "y", ""));
        verify(projects, times(1)).findByName(any());
    }

    private void assertInvalid(TextKeyRow row, long line, String reasonPart) {
        assertThatThrownBy(() -> processor.process(row))
                .isInstanceOfSatisfying(InvalidRowException.class, e -> {
                    assertThat(e.getLineNumber()).isEqualTo(line);
                    assertThat(e.getMessage()).contains(reasonPart);
                });
    }
}
