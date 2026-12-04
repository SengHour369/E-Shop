package com.example.eshop.admin.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.stereotype.Service;

/** Probes discovered instances; registry membership alone is never reported as healthy. */
@Service
public class ServiceHealthService {
    @org.springframework.beans.factory.annotation.Value("${eureka.client.service-url.defaultZone:http://localhost:8761/eureka/}")
    private String discoveryUrl = "http://localhost:8761/eureka/";
    @org.springframework.beans.factory.annotation.Value("${ai.inference-url:http://localhost:8000}")
    private String inferenceUrl = "http://localhost:8000";
    @org.springframework.beans.factory.annotation.Autowired(required=false)
    private org.springframework.cloud.netflix.eureka.EurekaClientConfigBean eurekaConfig;
    private final DiscoveryClient discovery;
    private final StaffSessionService staff;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
    private static final Map<String, String> DESCRIPTIONS = Map.of(
            "auth-service", "Identity, customers and permissions",
            "catalog-service", "Products, categories, brands, SKUs and inventory",
            "order-service", "Orders, returns and refunds",
            "payment-service", "Payments and transactions",
            "notification-service", "Notifications",
            "ai-service", "AI orchestration, tools and execution history",
            "admin-service", "Administration and monitoring",
            "api-gateway", "API routing",
            "discovery-server", "Eureka service discovery",
            "ai-inference", "AI intent routing provider adapter");

    public ServiceHealthService(DiscoveryClient discovery, StaffSessionService staff, ObjectMapper mapper) {
        this.discovery = discovery;
        this.staff = staff;
        this.mapper = mapper;
    }

    public List<ServiceStatus> current(String bearer) {
        staff.requireStaff();
        Set<String> names = new TreeSet<>(DESCRIPTIONS.keySet());
        names.addAll(discovery.getServices());
        return names.parallelStream().map(name -> check(name, bearer)).toList();
    }

    private ServiceStatus check(String name, String bearer) {
        String description = DESCRIPTIONS.getOrDefault(name, "Discovered application service");
        try {
            var instances = discovery.getInstances(name);
            if ("discovery-server".equals(name) && instances.isEmpty()) {
                URI base = URI.create(eurekaConfig == null ? discoveryUrl.split(",")[0] : eurekaConfig.getEurekaServerServiceUrls("defaultZone").get(0));
                instances = List.of(new org.springframework.cloud.client.DefaultServiceInstance("configured-eureka", name, base.getHost(), base.getPort() < 0 ? ("https".equals(base.getScheme()) ? 443 : 80) : base.getPort(), "https".equals(base.getScheme())));
            }
            if ("ai-inference".equals(name) && instances.isEmpty()) {
                URI base = URI.create(inferenceUrl);
                instances = List.of(new org.springframework.cloud.client.DefaultServiceInstance("configured-inference", name, base.getHost(), base.getPort() < 0 ? ("https".equals(base.getScheme()) ? 443 : 80) : base.getPort(), "https".equals(base.getScheme())));
            }
            if (instances.isEmpty()) return new ServiceStatus(name, description, "UNKNOWN", "No discovered instances", Instant.now());
            int up = 0;
            int down = 0;
            List<String> errors = new ArrayList<>();
            for (var instance : instances) {
                try {
                    URI uri = URI.create(instance.getUri().toString().replaceAll("/+$", "") + ("ai-inference".equals(name) ? "/health" : "/actuator/health"));
                    var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(2)).GET();
                    if (bearer != null) request.header("Authorization", bearer);
                    var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
                    if (response.statusCode() == 200 && "UP".equals(mapper.readTree(response.body()).path("status").asText())) up++;
                    else {
                        String status = "UNKNOWN";
                        try { status = mapper.readTree(response.body()).path("status").asText("UNKNOWN"); } catch (Exception ignored) {}
                        if (response.statusCode() == 503 && java.util.Set.of("DOWN","OUT_OF_SERVICE").contains(status)) down++;
                        errors.add("Health probe HTTP " + response.statusCode() + " (" + status + ")");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    errors.add("Health probe interrupted");
                } catch (Exception unavailable) {
                    errors.add("Health probe failed: " + unavailable.getClass().getSimpleName());
                }
            }
            return new ServiceStatus(name, description, up == instances.size() ? "UP" : up > 0 ? "DEGRADED" : down == instances.size() ? "DOWN" : "UNKNOWN",
                    errors.isEmpty() ? "All discovered instances healthy" : String.join("; ", errors), Instant.now());
        } catch (Exception unavailable) {
            return new ServiceStatus(name, description, "UNKNOWN", "Discovery unavailable: " + unavailable.getClass().getSimpleName(), Instant.now());
        }
    }

    public record ServiceStatus(String name, String description, String status, String detail, Instant checkedAt) {}
}
