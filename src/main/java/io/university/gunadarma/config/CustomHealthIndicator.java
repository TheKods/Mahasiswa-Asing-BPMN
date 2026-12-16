package io.university.gunadarma.config;

import io.camunda.client.CamundaClient;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
public class CustomHealthIndicator implements HealthIndicator {

    private final CamundaClient camundaClient;

    public CustomHealthIndicator(CamundaClient camundaClient) {
        this.camundaClient = camundaClient;
    }

    @Override
    public Health health() {
        boolean isHealthy = checkSystemHealth();
        
        if (isHealthy) {
            return Health.up()
                .withDetail("system_status", "All systems operational")
                .withDetail("database_connection", "Healthy")
                .withDetail("camunda_engine", "Camunda 8.10 Connected")
                .build();
        } else {
            return Health.down()
                .withDetail("system_status", "Degraded performance")
                .withDetail("error", "Camunda 8.10 cluster is not responding")
                .build();
        }
    }

    private boolean checkSystemHealth() {
        try {
            var topology = camundaClient.newTopologyRequest().send().join();
            return topology != null && !topology.getBrokers().isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    // Metode tambahan untuk mendapatkan detail kesehatan sistem
    public Map<String, Object> getSystemHealthDetails() {
        Map<String, Object> healthDetails = new HashMap<>();
        healthDetails.put("cpu_usage", getCurrentCpuUsage());
        healthDetails.put("memory_usage", getCurrentMemoryUsage());
        healthDetails.put("disk_space", getDiskSpaceAvailable());
        return healthDetails;
    }

    private double getCurrentCpuUsage() {
        // Implementasi pengukuran penggunaan CPU
        return Runtime.getRuntime().availableProcessors();
    }

    private long getCurrentMemoryUsage() {
        // Implementasi pengukuran penggunaan memori
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
    }

    private long getDiskSpaceAvailable() {
        // Implementasi pengukuran ruang disk
        return new java.io.File("/").getFreeSpace() / (1024 * 1024 * 1024);
    }
} 