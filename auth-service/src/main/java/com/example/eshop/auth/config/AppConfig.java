package com.example.eshop.auth.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
@RequiredArgsConstructor
public class AppConfig implements WebMvcConfigurer {

    private final ApiPermissionInterceptor apiPermissionInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Service identities are authorized by their internal security chains and method security.
        registry.addInterceptor(apiPermissionInterceptor)
                .excludePathPatterns(
                        "/actuator/health",
                        "/actuator/info",
                        "/internal/workflow-authorization/**",
                        "/api/v1/user/workflow-grants",
                        "/api/v1/user/workflow-grants/**",
                        "/internal/commerce/**",
                        "/internal/notifications/**",
                        "/internal/authorization/me",
                        "/internal/authorization/api-access",
                        "/internal/authorization/users/*/active",
                        "/api/v1/user/access",
                        "/api/v1/user/me/profile",
                        "/internal/ai/users",
                        "/internal/ai/profile",
                        "/internal/authorization/import-reviewers/**"
                );
    }

    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.configure(
                DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                false
        );
        objectMapper.disable(
                DeserializationFeature.FAIL_ON_IGNORED_PROPERTIES
        );
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(
                SerializationFeature.WRITE_DATES_AS_TIMESTAMPS
        );
        return objectMapper;
    }

    @Bean
    public MappingJackson2HttpMessageConverter mappingJackson2HttpMessageConverter(
            ObjectMapper objectMapper
    ) {
        MappingJackson2HttpMessageConverter converter =
                new MappingJackson2HttpMessageConverter(objectMapper);
        converter.setSupportedMediaTypes(List.of(
                MediaType.APPLICATION_JSON,
                MediaType.APPLICATION_OCTET_STREAM,
                MediaType.MULTIPART_FORM_DATA
        ));
        return converter;
    }

    @Bean
    public Validator validator() {
        return Validation.buildDefaultValidatorFactory().getValidator();
    }
}