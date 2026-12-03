package com.java.tms.importer;

import com.java.tms.audit.AuditorResolver;
import com.java.tms.exception.ConflictException;
import com.java.tms.exception.ResourceNotFoundException;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.repository.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.repository.JobRestartException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Lab 11, tasks 10-11: starts the import and reports its state.
 *
 * <p><b>Repeated import (task 11).</b> A Spring Batch job instance is identified by its IDENTIFYING parameters. Here
 * that is {@code fileHash} - the SHA-256 of the file CONTENT (not the name: a renamed copy is the same file, an edited
 * file is a new one). Starting a job with the same identifying parameters after a COMPLETED run throws
 * {@link JobInstanceAlreadyCompleteException} -> 409. With {@code force=true} one more identifying parameter
 * ({@code runId}, a random UUID) is added, which makes it a different job instance: a deliberate re-run.
 * A previous run that FAILED (e.g. the skip limit was exceeded) is not "complete": starting it again simply restarts it.
 */
@Service
public class ImportService {

    private final JobLauncher jobLauncher;
    private final Job importJob;
    private final JobExplorer jobExplorer;
    private final ImportFileResolver fileResolver;

    public ImportService(@Qualifier("importJobLauncher") JobLauncher jobLauncher,
                         @Qualifier(ImportConfig.JOB_NAME) Job importJob,
                         JobExplorer jobExplorer,
                         ImportFileResolver fileResolver) {
        this.jobLauncher = jobLauncher;
        this.importJob = importJob;
        this.jobExplorer = jobExplorer;
        this.fileResolver = fileResolver;
    }

    public ImportStartResponse start(String fileName, boolean force) {
        Path file = fileResolver.resolve(fileName);

        JobParametersBuilder builder = new JobParametersBuilder()
                .addString("fileHash", sha256(file), true)
                .addString("fileName", file.getFileName().toString(), false)
                .addString("filePath", file.toString(), false)
                .addString("startedBy", AuditorResolver.currentAuditor(), false);
        if (force) {
            builder.addString("runId", UUID.randomUUID().toString(), true);
        }
        JobParameters parameters = builder.toJobParameters();

        try {
            JobExecution execution = jobLauncher.run(importJob, parameters);
            return new ImportStartResponse(execution.getId(), execution.getStatus().name());
        } catch (JobInstanceAlreadyCompleteException e) {
            throw new ConflictException("The file '" + fileName
                    + "' has already been imported. Use force=true to run it again deliberately.");
        } catch (JobExecutionAlreadyRunningException e) {
            throw new ConflictException("The file '" + fileName + "' is being imported right now.");
        } catch (JobRestartException e) {
            throw new ConflictException("The previous import of '" + fileName + "' cannot be restarted: " + e.getMessage());
        } catch (org.springframework.batch.core.JobParametersInvalidException e) {
            throw new IllegalArgumentException("Invalid import parameters: " + e.getMessage(), e);
        }
    }

    public ImportStatusResponse status(long executionId) {
        JobExecution execution = jobExplorer.getJobExecution(executionId);
        if (execution == null) {
            throw new ResourceNotFoundException("Import execution not found: " + executionId);
        }

        long read = 0;
        long write = 0;
        long filter = 0;
        long skip = 0;
        long commits = 0;
        for (StepExecution step : execution.getStepExecutions()) {
            read += step.getReadCount();
            write += step.getWriteCount();
            filter += step.getFilterCount();
            skip += step.getSkipCount();
            commits += step.getCommitCount();
        }

        String failure = execution.getAllFailureExceptions().isEmpty()
                ? null
                : execution.getAllFailureExceptions().get(0).getMessage();

        return new ImportStatusResponse(
                execution.getId(),
                execution.getStatus().name(),
                execution.getExitStatus().getExitCode(),
                execution.getJobParameters().getString("fileName"),
                execution.getJobParameters().getString("startedBy"),
                execution.getStartTime(),
                execution.getEndTime(),
                read, write, filter, skip, commits, failure);
    }

    private static String sha256(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                digest.update(buffer, 0, n);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("Cannot hash the import file " + file.getFileName(), e);
        }
    }
}
