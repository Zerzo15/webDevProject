package com.example.webApplication.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.MultipartConfigElement;

/**
 * Serves uploaded product images from the configured directory and raises the
 * multipart limit to the 2 MB / 3 MB budget the product upload requires.
 * Uses a default so application.properties stays owned by Dev 1.
 */
@Configuration
public class CatalogWebConfiguration implements WebMvcConfigurer {

    private final String uploadDirectory;

    public CatalogWebConfiguration(
            @Value("${app.upload.dir:uploads}") String uploadDirectory) {
        this.uploadDirectory = uploadDirectory;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path root = Paths.get(uploadDirectory).toAbsolutePath().normalize();
        String location = root.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/uploads/**")
            .addResourceLocations(location)
            .setCachePeriod(86_400);
    }

    @Bean
    public MultipartConfigElement multipartConfigElement() {
        long maxFileBytes = 2L * 1024 * 1024;
        long maxRequestBytes = 3L * 1024 * 1024;
        return new MultipartConfigElement("", maxFileBytes, maxRequestBytes, 0);
    }
}
