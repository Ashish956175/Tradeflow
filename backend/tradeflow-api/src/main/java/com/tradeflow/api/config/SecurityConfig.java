package com.tradeflow.api.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {
        return NimbusJwtDecoder
                .withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtGrantedAuthoritiesConverter authoritiesConverter =
                new JwtGrantedAuthoritiesConverter();

        authoritiesConverter.setAuthoritiesClaimName("role");
        authoritiesConverter.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);

        return converter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            Converter<Jwt, ? extends AbstractAuthenticationToken>
                    jwtAuthenticationConverter
    ) throws Exception {

        http
                // Enable CORS for Flutter Web / browser clients
                .cors(Customizer.withDefaults())

                // Disable CSRF for the stateless REST API
                .csrf(csrf -> csrf.disable())

                // Use stateless authentication
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                // Configure authorization rules
                .authorizeHttpRequests(auth -> auth

                        // Public health endpoint
                        .requestMatchers(
                                HttpMethod.GET,
                                "/actuator/health",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs",
                                "/v3/api-docs/**"
                        ).permitAll()

                        // Public authentication endpoints
                        .requestMatchers(
                                HttpMethod.POST,

                                "/api/v1/auth/register",
                                "/api/v1/auth/login"
                        ).permitAll()

                        // Organization onboarding
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/organizations/onboard"
                        ).hasAnyRole("BUYER", "SUPPLIER")

                        // Legacy organization creation: admin only
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/organizations"
                        ).hasRole("ADMIN")

                        // Organization reads
                                // Only administrators can list all organizations.
                                .requestMatchers(
                                        HttpMethod.GET,
                                        "/api/v1/organizations"
                                ).hasRole("ADMIN")

                                // Authenticated users can request an organization by ID.
                                // OrganizationService enforces ownership for non-admin users.
                                .requestMatchers(
                                        HttpMethod.GET,
                                        "/api/v1/organizations/*"
                                ).authenticated()

                        // Create a buyer-supplier relationship
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/relationships"
                        ).authenticated()

                        // View buyer-supplier relationships
                        // Ownership is checked in RelationshipService
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/relationships/**"
                        ).authenticated()

                        // Approve or reject a relationship
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/v1/relationships/*/approve",
                                "/api/v1/relationships/*/reject"
                        ).authenticated()

                        // Procurement request creation
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/procurement-requests"
                        ).authenticated()

                        // Procurement request reads
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/procurement-requests",
                                "/api/v1/procurement-requests/**"
                        ).authenticated()

                        // Submit a quotation
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/quotations"
                        ).authenticated()

                        // Accept or reject a quotation
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/v1/quotations/*/accept",
                                "/api/v1/quotations/*/reject"
                        ).authenticated()

                        // Create an order from an accepted quotation
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/orders/quotation/*"
                        ).authenticated()

                        // Create a payment (membership BUYER capability enforced in PaymentService)
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/payments"
                        ).authenticated()

                        // Create a shipment
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/shipments"
                        ).authenticated()

                        // Product catalogue: buyers, suppliers, and admins can read
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/products",
                                "/api/v1/products/**"
                        ).hasAnyRole("BUYER", "SUPPLIER", "ADMIN")

                        // Only suppliers and admins can create products
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/products"
                        ).hasAnyRole("SUPPLIER", "ADMIN")


                        // Inventory transaction history and low-stock alerts: admin only
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/inventory/transactions",
                                "/api/v1/inventory/low-stock",
                                "/api/v1/inventory/summary",
                                "/api/v1/inventory/valuation",
                                "/api/v1/inventory/analytics"
                        ).hasRole("ADMIN")

                        // Manual inventory operations: admin only
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/inventory/stock-in",
                                "/api/v1/inventory/stock-out",
                                "/api/v1/inventory/adjust"
                        ).hasRole("ADMIN")
                        // All remaining endpoints require authentication.
                        // IMPORTANT: Keep this rule last.
                        .anyRequest().authenticated()
                )

                // Configure JWT authentication
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(
                                        jwtAuthenticationConverter
                                )
                        )
                );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${tradeflow.cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}")
            List<String> allowedOriginPatterns
    ) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(allowedOriginPatterns);
        configuration.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        );
        configuration.setAllowedHeaders(
                List.of("Authorization", "Content-Type", "X-Organization-Id")
        );
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
