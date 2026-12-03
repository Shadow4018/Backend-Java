package com.java.tms.importer;

import com.java.tms.domain.model.TextKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.SkipListener;
import org.springframework.batch.item.file.FlatFileParseException;

/**
 * Lab 11, task 8: every skipped row is logged with its line number and the reason, one line per row.
 * Logger name {@code IMPORT}: {@code docker compose logs}/console lines can be found with that word.
 */
public class ImportSkipLogger implements SkipListener<TextKeyRow, TextKey> {

    private static final Logger LOG = LoggerFactory.getLogger("IMPORT");

    private final String fileName;

    public ImportSkipLogger(String fileName) {
        this.fileName = fileName;
    }

    /** The row could not even be parsed (e.g. a wrong number of columns). */
    @Override
    public void onSkipInRead(Throwable t) {
        if (t instanceof FlatFileParseException parseError) {
            Throwable cause = parseError.getCause() != null ? parseError.getCause() : parseError;
            LOG.warn("Import skip: file={} line={} stage=read reason={}", fileName, parseError.getLineNumber(), cause.getMessage());
        } else {
            LOG.warn("Import skip: file={} stage=read reason={}", fileName, t.getMessage());
        }
    }

    /** The row was parsed but broke a validation rule. */
    @Override
    public void onSkipInProcess(TextKeyRow row, Throwable t) {
        LOG.warn("Import skip: file={} line={} stage=validate reason={}", fileName, row.lineNumber(), t.getMessage());
    }

    @Override
    public void onSkipInWrite(TextKey item, Throwable t) {
        LOG.warn("Import skip: file={} stage=write key={} reason={}", fileName, item.getKeyName(), t.getMessage());
    }
}
