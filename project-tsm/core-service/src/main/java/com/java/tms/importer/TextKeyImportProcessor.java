package com.java.tms.importer;

import com.java.tms.domain.model.TextKey;
import com.java.tms.repository.ProjectRepository;
import com.java.tms.repository.TextKeyRepository;
import org.springframework.batch.item.ItemProcessor;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Lab 11, task 7: the "P" of the chunk (read - PROCESS - write).
 * <ul>
 *     <li>validates the row; a broken row -> {@link InvalidRowException} (the step skips it, task 8);</li>
 *     <li>the text key does not exist yet -> returns a NEW entity (the writer inserts it);</li>
 *     <li>it exists and something differs -> changes it and returns it (the writer updates it);</li>
 *     <li>it exists and nothing differs -> returns {@code null}: Spring Batch FILTERS the item (counted as
 *         "filter", not written, no needless UPDATE and no empty history revision).</li>
 * </ul>
 * An instance lives for one step execution ({@code @StepScope} in {@link ImportConfig}), so the maps below
 * never leak from one import to another. It may be called again for the same row when Spring Batch re-processes
 * a chunk after a skipped item, so it must give the same answer for the same row - it does.
 */
public class TextKeyImportProcessor implements ItemProcessor<TextKeyRow, TextKey> {

    static final int MAX_KEY_LENGTH = 255;
    static final int MAX_SOURCE_TEXT_LENGTH = 5000;
    static final int MAX_CONTEXT_LENGTH = 1000;
    private static final Pattern KEY_NAME = Pattern.compile("[A-Za-z0-9_.-]+");

    private final ProjectRepository projectRepository;
    private final TextKeyRepository textKeyRepository;

    /** project name -> id, so a file with thousands of rows asks the database for each project once. */
    private final Map<String, Integer> projectIds = new HashMap<>();
    /** "project|key" -> line of its FIRST occurrence in this file; a second occurrence is a duplicate. */
    private final Map<String, Long> firstSeen = new HashMap<>();

    public TextKeyImportProcessor(ProjectRepository projectRepository, TextKeyRepository textKeyRepository) {
        this.projectRepository = projectRepository;
        this.textKeyRepository = textKeyRepository;
    }

    @Override
    public TextKey process(TextKeyRow row) {
        validate(row);

        String dedupKey = row.projectName() + "|" + row.keyName();
        Long first = firstSeen.putIfAbsent(dedupKey, row.lineNumber());
        if (first != null && first != row.lineNumber()) {
            throw new InvalidRowException(row.lineNumber(),
                    "duplicate of the key '" + row.keyName() + "' from line " + first + " of the same file");
        }

        Integer projectId = projectId(row);
        String contextNote = blankToNull(row.contextNote());

        Optional<TextKey> existing = textKeyRepository.findFirstByProjectIdAndKeyName(projectId, row.keyName());
        if (existing.isEmpty()) {
            TextKey created = new TextKey();
            created.setProject(projectRepository.getReferenceById(projectId));
            created.setKeyName(row.keyName());
            created.setSourceText(row.sourceText());
            created.setContextNote(contextNote);
            return created;
        }

        TextKey current = existing.get();
        if (row.sourceText().equals(current.getSourceText())
                && java.util.Objects.equals(contextNote, blankToNull(current.getContextNote()))) {
            return null; // unchanged -> filtered
        }
        current.setSourceText(row.sourceText());
        current.setContextNote(contextNote);
        return current;
    }

    private Integer projectId(TextKeyRow row) {
        Integer cached = projectIds.get(row.projectName());
        if (cached != null) {
            return cached;
        }
        Integer id = projectRepository.findByName(row.projectName())
                .orElseThrow(() -> new InvalidRowException(row.lineNumber(),
                        "project '" + row.projectName() + "' does not exist"))
                .getId();
        projectIds.put(row.projectName(), id);
        return id;
    }

    private static void validate(TextKeyRow row) {
        if (isBlank(row.projectName())) {
            throw new InvalidRowException(row.lineNumber(), "projectName is empty");
        }
        if (isBlank(row.keyName())) {
            throw new InvalidRowException(row.lineNumber(), "keyName is empty");
        }
        if (row.keyName().length() > MAX_KEY_LENGTH) {
            throw new InvalidRowException(row.lineNumber(), "keyName is longer than " + MAX_KEY_LENGTH + " characters");
        }
        if (!KEY_NAME.matcher(row.keyName()).matches()) {
            throw new InvalidRowException(row.lineNumber(),
                    "keyName '" + row.keyName() + "' may contain only letters, digits, '.', '_' and '-'");
        }
        if (isBlank(row.sourceText())) {
            throw new InvalidRowException(row.lineNumber(), "sourceText is empty");
        }
        if (row.sourceText().length() > MAX_SOURCE_TEXT_LENGTH) {
            throw new InvalidRowException(row.lineNumber(), "sourceText is longer than " + MAX_SOURCE_TEXT_LENGTH + " characters");
        }
        if (row.contextNote() != null && row.contextNote().length() > MAX_CONTEXT_LENGTH) {
            throw new InvalidRowException(row.lineNumber(), "contextNote is longer than " + MAX_CONTEXT_LENGTH + " characters");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String blankToNull(String value) {
        return isBlank(value) ? null : value;
    }
}
