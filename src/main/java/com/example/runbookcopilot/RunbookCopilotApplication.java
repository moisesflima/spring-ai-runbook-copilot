package com.example.runbookcopilot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring AI Runbook Copilot Application.
 * Monolithic modular architecture with hexagonal structure.
 */
@SpringBootApplication
@EnableScheduling
@EntityScan(basePackages = "com.example.runbookcopilot.adapters.out.persistence")
@EnableJpaRepositories(basePackages = "com.example.runbookcopilot.adapters.out.persistence")
public class RunbookCopilotApplication {

    public static void main(String[] args) {
        SpringApplication.run(RunbookCopilotApplication.class, args);
    }
}