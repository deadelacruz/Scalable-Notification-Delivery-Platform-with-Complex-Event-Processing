package com.notification.platform.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Swagger/OpenAPI Configuration
 * 
 * Purpose: Configures OpenAPI 3.0 documentation for the Notification Platform API.
 * This enables interactive API documentation accessible at /swagger-ui.html
 * and OpenAPI spec at /v3/api-docs
 * 
 * Benefits:
 * - Self-documenting API
 * - Interactive testing interface
 * - Client code generation support
 * - API contract documentation
 */
@Configuration
public class SwaggerConfig {
    
    /**
     * Configures OpenAPI documentation
     * 
     * @return OpenAPI configuration bean
     */
    @Bean
    public OpenAPI notificationPlatformOpenAPI() {
        // Define server information
        Server localServer = new Server();
        localServer.setUrl("http://localhost:8080");
        localServer.setDescription("Local Development Server");
        
        Server dockerServer = new Server();
        dockerServer.setUrl("http://localhost:8080");
        dockerServer.setDescription("Docker Container Server");
        
        // Define API contact information
        Contact contact = new Contact();
        contact.setName("Notification Platform Team");
        contact.setEmail("support@notification-platform.com");
        contact.setUrl("https://github.com/notification-platform");
        
        // Define API license
        License license = new License();
        license.setName("MIT License");
        license.setUrl("https://opensource.org/licenses/MIT");
        
        // Define API information
        Info info = new Info()
                .title("Notification Delivery Platform API")
                .version("1.0.0")
                .description("""
                    A scalable notification delivery platform with Complex Event Processing (CEP) capabilities.
                    
                    ## Features
                    - Multi-channel notification delivery (Email, SMS)
                    - Asynchronous queue-based processing
                    - Complex Event Processing (CEP) rules
                    - Retry mechanism with exponential backoff
                    - Dead Letter Queue for failed notifications
                    - Real-time status tracking
                    - Scheduled notifications
                    
                    ## Architecture
                    Built with Clean Architecture principles, SOLID design patterns, and modern Java features.
                    
                    ## Rate Limits
                    - Default: 1000+ notifications per second
                    - Configurable via application.yml
                    
                    ## Authentication
                    Currently no authentication required. In production, implement OAuth2 or API keys.
                    """)
                .contact(contact)
                .license(license);
        
        // Build and return OpenAPI configuration
        return new OpenAPI()
                .info(info)
                .servers(List.of(localServer, dockerServer));
    }
}

