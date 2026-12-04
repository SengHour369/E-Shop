package com.example.eshop.admin.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.security.access.AccessDeniedException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ServiceHealthServiceTest {
    @Test void probesActualHealthAndDoesNotTreatMissingRegistrationAsUp() throws Exception {
        var discovery = mock(DiscoveryClient.class);
        var staff = mock(StaffSessionService.class);
        var server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/actuator/health", exchange -> {
            assertThat(exchange.getRequestHeaders().getFirst("Authorization")).isEqualTo("Bearer test");
            byte[] body = "{\"status\":\"UP\"}".getBytes();
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
        try {
            when(discovery.getServices()).thenReturn(List.of("catalog-service"));
            var live = new DefaultServiceInstance("one", "catalog-service", "localhost", server.getAddress().getPort(), false);
            when(discovery.getInstances("catalog-service")).thenReturn(List.of(live));
            var service = new ServiceHealthService(discovery, staff, new ObjectMapper());
            var eureka = new org.springframework.cloud.netflix.eureka.EurekaClientConfigBean();
            eureka.setServiceUrl(java.util.Map.of("defaultZone","http://localhost:"+server.getAddress().getPort()+"/eureka/"));
            org.springframework.test.util.ReflectionTestUtils.setField(service,"eurekaConfig",eureka);
            assertThat(service.current("Bearer test")).anySatisfy(row -> {
                assertThat(row.name()).isEqualTo("discovery-server");
                assertThat(row.status()).isEqualTo("UP");
            }).anySatisfy(row -> {
                assertThat(row.name()).isEqualTo("catalog-service");
                assertThat(row.status()).isEqualTo("UP");
            }).anySatisfy(row -> {
                assertThat(row.name()).isEqualTo("payment-service");
                assertThat(row.status()).isEqualTo("UNKNOWN");
            });
            server.removeContext("/actuator/health");
            assertThat(service.current("Bearer test")).anySatisfy(row -> {
                assertThat(row.name()).isEqualTo("catalog-service");
                assertThat(row.status()).isEqualTo("UNKNOWN");
                assertThat(row.detail()).contains("404");
            });
        } finally { server.stop(0); }
    }
    @Test void rejectsUnauthorizedCallerBeforeDiscovery() {
        var discovery = mock(DiscoveryClient.class);
        var staff = mock(StaffSessionService.class);
        doThrow(new AccessDeniedException("Staff access is required")).when(staff).requireStaff();
        assertThatThrownBy(() -> new ServiceHealthService(discovery, staff, new ObjectMapper()).current("Bearer test"))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(discovery);
    }
}
