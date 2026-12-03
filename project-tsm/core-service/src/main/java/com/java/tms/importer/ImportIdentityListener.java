package com.java.tms.importer;

import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.StepExecutionListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

/**
 * Lab 11, task 9: the import has its OWN identity.
 * The job runs on a separate thread, where nobody is logged in; without this listener the auditing would write
 * {@code system} and the audit could not tell the import from any other background work. Before the step starts, the
 * thread gets a {@code SecurityContext} whose user is {@code app.import.identity} (default {@code import-job}); the
 * ordinary {@code AuditorResolver} then returns it for createdBy/updatedBy AND for the Envers revision author.
 * The step reads, processes and writes on this same thread, so the thread-local context is visible everywhere.
 * After the step the context is removed - the thread must not keep an identity.
 */
public class ImportIdentityListener implements StepExecutionListener {

    private final String identity;

    public ImportIdentityListener(String identity) {
        this.identity = identity;
    }

    @Override
    public void beforeStep(StepExecution stepExecution) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                identity, null, List.of(new SimpleGrantedAuthority("ROLE_IMPORT"))));
        SecurityContextHolder.setContext(context);
    }

    @Override
    public ExitStatus afterStep(StepExecution stepExecution) {
        SecurityContextHolder.clearContext();
        return stepExecution.getExitStatus();
    }
}
