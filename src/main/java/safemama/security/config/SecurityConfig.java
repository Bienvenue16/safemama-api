package safemama.security.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import safemama.common.dto.ApiErrorResponse;
import safemama.security.repository.UtilisateurRepository;
import safemama.security.service.JwtService;
import tools.jackson.databind.json.JsonMapper;

/**
 * Configuration principale Spring Security 7 de SafeMama.AI :
 * - API REST stateless authentifiée par JWT HS256
 * - Hachage des mots de passe en Argon2id
 * - Contrôle d'accès par rôles (RBAC) au niveau URL et méthodes (@PreAuthorize)
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Paramètres OWASP / Spring Security recommandés pour Argon2id
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    public JwtEncoder jwtEncoder(SecurityProperties properties) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(buildHmacSecretKey(properties)));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecurityProperties properties) {
        return NimbusJwtDecoder.withSecretKey(buildHmacSecretKey(properties))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtService jwtService,
            UtilisateurRepository utilisateurRepository,
            JsonMapper jsonMapper
    ) throws Exception {
        var jwtFilter = new JwtAuthenticationFilter(jwtService, utilisateurRepository);

        return http
                // API stateless par JWT (pas de cookie de session) → CSRF désactivé
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                // En-têtes HTTP défensifs OWASP (Referer désactivé pour éviter toute fuite d'URL)
                .headers(headers -> headers
                        .referrerPolicy(rp -> rp.policy(ReferrerPolicy.NO_REFERRER))
                )
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authEx) ->
                                writeErrorResponse(res, req, jsonMapper, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentification requise"))
                        .accessDeniedHandler((req, res, deniedEx) ->
                                writeErrorResponse(res, req, jsonMapper, HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Accès refusé"))
                )
                .authorizeHttpRequests(auth -> auth
                        // Endpoints publics uniquement : connexion, réinitialisation de mot de passe,
                        // webhook Plivo (sécurisé par secret) + Swagger
                        .requestMatchers("/api/v1/auth/login").permitAll()
                        .requestMatchers(
                                "/api/v1/auth/reset-password/request",
                                "/api/v1/auth/reset-password/confirm"
                        ).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/communications/webhooks/plivo/dtmf").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // Zone d'administration strictement réservée au rôle ADMIN
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        // Principe "Deny by Default" : tout le reste nécessite un JWT valide
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        List<String> allowedOrigins = (properties.cors() != null && properties.cors().allowedOrigins() != null)
                ? properties.cors().allowedOrigins()
                : List.of("http://localhost:4200");
        config.setAllowedOriginPatterns(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private SecretKey buildHmacSecretKey(SecurityProperties properties) {
        if (properties.jwt() == null || properties.jwt().secret() == null || properties.jwt().secret().isBlank()) {
            throw new IllegalStateException("La propriété safemama.security.jwt.secret est obligatoire");
        }
        byte[] keyBytes = Base64.getDecoder().decode(properties.jwt().secret());
        if (keyBytes.length < 32) {
            throw new IllegalStateException("La clé secrète JWT doit faire au moins 256 bits (32 octets)");
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    private void writeErrorResponse(
            HttpServletResponse response,
            HttpServletRequest request,
            JsonMapper jsonMapper,
            HttpStatus status,
            String code,
            String message
    ) throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        ApiErrorResponse payload = new ApiErrorResponse(
                Instant.now(),
                status.value(),
                code,
                message,
                request.getRequestURI(),
                null
        );
        response.getWriter().write(jsonMapper.writeValueAsString(payload));
    }
}