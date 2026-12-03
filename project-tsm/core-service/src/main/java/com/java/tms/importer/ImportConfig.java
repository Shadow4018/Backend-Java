package com.java.tms.importer;

import com.java.tms.domain.model.TextKey;
import com.java.tms.repository.ProjectRepository;
import com.java.tms.repository.TextKeyRepository;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.DefaultJobParametersValidator;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.launch.support.TaskExecutorJobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemWriter;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.LineMapper;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.item.file.transform.DelimitedLineTokenizer;
import org.springframework.batch.item.file.transform.FieldSet;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Lab 11, tasks 6-9: the chunk-oriented import job.
 *
 * <pre>
 * importTextKeysJob
 *   └─ importTextKeysStep   chunk(app.import.chunk-size)
 *        reader    FlatFileItemReader   CSV line -> TextKeyRow
 *        processor TextKeyImportProcessor   validate / new / changed / unchanged(null)
 *        writer    saveAll              one transaction per chunk
 *        skip      InvalidRowException + FlatFileParseException, at most app.import.skip-limit
 * </pre>
 */
@Configuration
@EnableConfigurationProperties(ImportProperties.class)
public class ImportConfig {

    public static final String JOB_NAME = "importTextKeysJob";

    /**
     * A launcher that runs the job on ANOTHER thread and returns at once (task 10: 202 + execution id).
     * Spring Boot's own {@code jobLauncher} is synchronous: the HTTP request would wait for the whole import.
     */
    @Bean("importJobLauncher")
    public JobLauncher importJobLauncher(JobRepository jobRepository) throws Exception {
        TaskExecutorJobLauncher launcher = new TaskExecutorJobLauncher();
        launcher.setJobRepository(jobRepository);
        launcher.setTaskExecutor(new SimpleAsyncTaskExecutor("import-"));
        launcher.afterPropertiesSet();
        return launcher;
    }

    @Bean(JOB_NAME)
    public Job importTextKeysJob(JobRepository jobRepository, Step importTextKeysStep) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .validator(new DefaultJobParametersValidator(
                        new String[]{"fileName", "filePath", "fileHash"},
                        new String[]{"startedBy", "runId"}))
                .start(importTextKeysStep)
                .build();
    }

    @Bean
    public Step importTextKeysStep(JobRepository jobRepository,
                                   PlatformTransactionManager transactionManager,
                                   ImportProperties properties,
                                   FlatFileItemReader<TextKeyRow> textKeyReader,
                                   TextKeyImportProcessor textKeyProcessor,
                                   ItemWriter<TextKey> textKeyWriter,
                                   ImportSkipLogger importSkipLogger) {
        return new StepBuilder("importTextKeysStep", jobRepository)
                .<TextKeyRow, TextKey>chunk(properties.getChunkSize(), transactionManager)
                .reader(textKeyReader)
                .processor(textKeyProcessor)
                .writer(textKeyWriter)
                .faultTolerant()
                .skip(InvalidRowException.class)
                .skip(FlatFileParseException.class)
                .skipLimit(properties.getSkipLimit())
                .listener(new ImportIdentityListener(properties.getIdentity()))
                .listener(importSkipLogger)
                .build();
    }

    /** Step scope: a new reader per execution, the file comes from the job parameters. */
    @Bean
    @StepScope
    public FlatFileItemReader<TextKeyRow> textKeyReader(@Value("#{jobParameters['filePath']}") String filePath) {
        DelimitedLineTokenizer tokenizer = new DelimitedLineTokenizer();
        tokenizer.setNames("projectName", "keyName", "sourceText", "contextNote");
        tokenizer.setStrict(true); // a row with a wrong number of columns is an error (skipped, logged), not silently padded

        LineMapper<TextKeyRow> lineMapper = (line, lineNumber) -> {
            FieldSet fields = tokenizer.tokenize(line);
            return new TextKeyRow(lineNumber,
                    fields.readString("projectName").trim(),
                    fields.readString("keyName").trim(),
                    fields.readString("sourceText"),
                    fields.readString("contextNote"));
        };

        return new FlatFileItemReaderBuilder<TextKeyRow>()
                .name("textKeyReader")
                .resource(new FileSystemResource(filePath))
                .encoding("UTF-8")
                .linesToSkip(1) // the header
                .lineMapper(lineMapper)
                .build();
    }

    @Bean
    @StepScope
    public TextKeyImportProcessor textKeyProcessor(ProjectRepository projectRepository, TextKeyRepository textKeyRepository) {
        return new TextKeyImportProcessor(projectRepository, textKeyRepository);
    }

    @Bean
    public ItemWriter<TextKey> textKeyWriter(TextKeyRepository textKeyRepository) {
        return chunk -> textKeyRepository.saveAll(chunk.getItems());
    }

    @Bean
    @StepScope
    public ImportSkipLogger importSkipLogger(@Value("#{jobParameters['fileName']}") String fileName) {
        return new ImportSkipLogger(fileName);
    }
}
