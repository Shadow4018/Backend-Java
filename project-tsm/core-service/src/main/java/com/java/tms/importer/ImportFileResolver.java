package com.java.tms.importer;

import com.java.tms.exception.ResourceNotFoundException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

/**
 * Lab 11, task 12: turns the file NAME from a request into a real file - and refuses anything that could point
 * outside the import directory (path traversal: {@code ../../etc/passwd}, {@code /etc/passwd}, {@code C:\x.csv},
 * {@code sub/file.csv}, symbolic links out of the directory, ...). Three independent layers:
 * <ol>
 *     <li>a whitelist: only letters, digits, dot, underscore, hyphen and the {@code .csv} extension - no separator
 *         of any kind can pass, and no {@code ..};</li>
 *     <li>the resolved path is normalised and must still start with the import directory;</li>
 *     <li>the real path (symbolic links resolved) must also be inside the real import directory.</li>
 * </ol>
 */
@Component
public class ImportFileResolver {

    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,99}\\.csv");

    private final ImportProperties properties;

    public ImportFileResolver(ImportProperties properties) {
        this.properties = properties;
    }

    public Path resolve(String fileName) {
        if (fileName == null || !SAFE_NAME.matcher(fileName).matches() || fileName.contains("..")) {
            throw new IllegalArgumentException(
                    "Invalid file name: only a plain name of the form letters/digits/./_/- ending with .csv is allowed (no paths)");
        }

        Path base = Path.of(properties.getDirectory()).toAbsolutePath().normalize();
        Path candidate = base.resolve(fileName).normalize();
        if (!candidate.startsWith(base)) {
            throw new IllegalArgumentException("Invalid file name: the file must be inside the import directory");
        }
        if (!Files.isRegularFile(candidate)) {
            throw new ResourceNotFoundException("Import file not found: " + fileName);
        }

        try {
            Path real = candidate.toRealPath();
            if (!real.startsWith(base.toRealPath())) {
                throw new IllegalArgumentException("Invalid file name: the file must be inside the import directory");
            }
            return real;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot access the import file " + fileName, e);
        }
    }
}
