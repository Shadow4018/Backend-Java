package com.java.tms.report;

import freemarker.template.TemplateExceptionHandler;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.util.Locale;

/**
 * Lab 12, task 1: FreeMarker used as a plain library (no Spring MVC view resolver): templates are read from
 * {@code classpath:/reports/templates}. Pages are {@code *.ftlx} files, so FreeMarker escapes every
 * {@code ${...}} for XML automatically - the result is well-formed XHTML, which openhtmltopdf requires.
 */
@org.springframework.context.annotation.Configuration
@EnableConfigurationProperties(ReportProperties.class)
public class ReportConfig {

    @Bean("reportTemplates")
    public freemarker.template.Configuration reportTemplates() {
        freemarker.template.Configuration cfg =
                new freemarker.template.Configuration(freemarker.template.Configuration.VERSION_2_3_34);
        cfg.setClassLoaderForTemplateLoading(ReportConfig.class.getClassLoader(), "reports/templates");
        cfg.setDefaultEncoding("UTF-8");
        cfg.setLocale(Locale.forLanguageTag("uk"));
        cfg.setNumberFormat("0"); // plain numbers, no locale grouping
        // task 6: a mistake in a template must stop the rendering (RETHROW), never print a half-filled page
        cfg.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        cfg.setLogTemplateExceptions(false);
        cfg.setWrapUncheckedExceptions(true);
        return cfg;
    }
}
