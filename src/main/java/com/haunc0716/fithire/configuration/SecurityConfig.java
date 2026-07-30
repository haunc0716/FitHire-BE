package com.haunc0716.fithire.configuration;

import com.haunc0716.fithire.dto.common.response.ApiErrorResponse;
import com.haunc0716.fithire.speech.validator.SpeechAudioValidationProperties;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties({
        AuthProperties.class,
        CorsProperties.class,
        MailProperties.class,
        CvAiProperties.class,
        CvGeminiProperties.class,
        AtsV2ScoringProperties.class,
        InterviewAiProperties.class,
        InterviewOpenAiProperties.class,
        InterviewVoiceProperties.class,
        SpeechToTextProperties.class,
        SpeechAudioValidationProperties.class
})
public class SecurityConfig {

        @Bean
        public SecurityFilterChain securityFilterChain(
                        HttpSecurity http,
                        JwtAuthenticationFilter jwtAuthenticationFilter,
                        ObjectMapper objectMapper) throws Exception {
                http
                                .csrf(AbstractHttpConfigurer::disable)
                                .cors(Customizer.withDefaults())
                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                .authorizeHttpRequests(authorize -> authorize
                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/auth/google",
                                                                "/api/auth/login",
                                                                "/api/auth/register",
                                                                "/api/auth/refresh",
                                                                "/api/auth/logout",
                                                                "/api/auth/verify-email",
                                                                "/api/auth/resend-verification-code",
                                                                "/api/auth/forgot-password",
                                                                "/api/auth/reset-password")
                                                .permitAll()
                                                // PayOS webhook: PayOS server goi ma KHONG kem Authorization header,
                                                // nen can permitAll de khong bi 401. Chi chap nhan POST, va
                                                // phan xac thuc checksum se thuc hien trong PayOSController.
                                                .requestMatchers(HttpMethod.POST, "/api/payments/payos/webhook").permitAll()
                                                // Merchant dashboard/health-check co the goi GET de xac minh webhook URL.
                                                // Neu khong mo GET thi dashboard se bao webhook khong hoat dong va tra 401.
                                                .requestMatchers(HttpMethod.GET, "/api/payments/payos/webhook").permitAll()
                                                .requestMatchers(HttpMethod.GET, "/api/subscriptions/plans").permitAll()
                                                .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
                                                                "/v3/api-docs/**", "/v3/api-docs.yaml")
                                                .permitAll()
                                                .requestMatchers(HttpMethod.GET, "/error").permitAll()
                                                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                                                .anyRequest().authenticated())
                                .exceptionHandling(exception -> exception
                                                .authenticationEntryPoint((request, response,
                                                                authException) -> writeError(response, objectMapper,
                                                                                HttpStatus.UNAUTHORIZED,
                                                                                "Unauthorized.",
                                                                                request.getRequestURI()))
                                                .accessDeniedHandler((request, response,
                                                                accessDeniedException) -> writeError(response,
                                                                                objectMapper, HttpStatus.FORBIDDEN,
                                                                                "Forbidden.", request.getRequestURI())))
                                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

                return http.build();
        }

        @Bean
        public CorsConfigurationSource corsConfigurationSource(CorsProperties corsProperties) {
                CorsConfiguration corsConfiguration = new CorsConfiguration();
                corsConfiguration.setAllowedOrigins(corsProperties.getAllowedOriginsList());
                corsConfiguration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
                corsConfiguration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With", "Accept", "Origin"));
                corsConfiguration.setExposedHeaders(List.of("Authorization", "Set-Cookie"));
                corsConfiguration.setAllowCredentials(true);
                corsConfiguration.setMaxAge(3600L);


                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                source.registerCorsConfiguration("/**", corsConfiguration);
                return source;
        }

        @Bean
        public PasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder();
        }

        private void writeError(
                        HttpServletResponse response,
                        ObjectMapper objectMapper,
                        HttpStatus status,
                        String message,
                        String path) throws java.io.IOException {
                response.setStatus(status.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                objectMapper.writeValue(response.getWriter(), new ApiErrorResponse(
                                Instant.now(),
                                status.value(),
                                status.getReasonPhrase(),
                                message,
                                path,
                                null));
        }
}
