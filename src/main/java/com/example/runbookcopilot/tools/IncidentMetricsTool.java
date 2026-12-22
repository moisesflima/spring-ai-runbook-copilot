package com.example.runbookcopilot.tools;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Random;

/**
 * Read-only tool for retrieving incident metrics.
 * This is a simulated tool - in production would query actual monitoring systems.
 */
@Component
public class IncidentMetricsTool {

    private static final Logger log = LoggerFactory.getLogger(IncidentMetricsTool.class);
    private final Random random = new Random();

    /**
     * Gets synthetic metrics for an incident.
     * This is a read-only tool that returns simulated data for demonstration.
     */
    @Tool(description = "Get synthetic metrics for an incident (CPU, memory, latency, error rate)")
    public Metrics getIncidentMetrics(@ToolParam(description = "Incident ID") String incidentId) {
        log.info("Fetching metrics for incident: {}", incidentId);

        // Simulate metrics based on incident ID
        return new Metrics(
            incidentId,
            45.0 + random.nextDouble() * 30.0, // CPU %
            60.0 + random.nextDouble() * 25.0, // Memory %
            150.0 + random.nextDouble() * 300.0, // Latency p99 ms
            random.nextDouble() * 0.05, // Error rate
            1000 + random.nextInt(5000), // Requests per minute
            "2024-01-15T10:30:00Z" // Timestamp
        );
    }

    /**
     * Gets synthetic metrics for a service.
     */
    @Tool(description = "Get synthetic metrics for a service")
    public Metrics getServiceMetrics(@ToolParam(description = "Service name") String serviceName) {
        log.info("Fetching metrics for service: {}", serviceName);

        return new Metrics(
            serviceName + "-metrics",
            30.0 + random.nextDouble() * 40.0,
            50.0 + random.nextDouble() * 30.0,
            100.0 + random.nextDouble() * 200.0,
            random.nextDouble() * 0.02,
            5000 + random.nextInt(10000),
            "2024-01-15T10:30:00Z"
        );
    }

    public record Metrics(
        String incidentId,
        double cpuPercent,
        double memoryPercent,
        double latencyP99Ms,
        double errorRate,
        int requestsPerMinute,
        String timestamp
    ) {}
}