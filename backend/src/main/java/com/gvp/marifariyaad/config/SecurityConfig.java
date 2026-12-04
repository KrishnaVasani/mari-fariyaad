package com.gvp.marifariyaad.config;

import com.gvp.marifariyaad.security.CustomUserDetailsService;
import com.gvp.marifariyaad.security.JwtAuthenticationFilter;
import com.gvp.marifariyaad.security.RestAccessDeniedHandler;
import com.gvp.marifariyaad.security.RestAuthenticationEntryPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Stateless JWT-backed Spring Security configuration with role-based access control.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final CustomUserDetailsService userDetailsService;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;
    private final RestAccessDeniedHandler restAccessDeniedHandler;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("http://localhost:*", "http://127.0.0.1:*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With", "Accept"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                    .authenticationEntryPoint(restAuthenticationEntryPoint)
                    .accessDeniedHandler(restAccessDeniedHandler))
            .authorizeHttpRequests(auth -> auth
                    // Public static assets
                    .requestMatchers("/css/**", "/js/**", "/lang/**", "/uploads/**", "/favicon.ico").permitAll()
                    // Public informational and auth pages
                    .requestMatchers(
                            "/", "/index.html", "/about.html", "/faq.html", "/contact.html",
                            "/departments.html", "/hostels.html",
                            "/login.html", "/admin-login.html", "/register.html",
                            "/forgot-password.html"
                    ).permitAll()
                    // Public auth API endpoints
                    .requestMatchers(
                            "/api/auth/register",
                            "/api/auth/resend-registration-otp",
                            "/api/auth/verify-registration",
                            "/api/auth/login",
                            "/api/auth/logout",
                            "/api/auth/forgot-password",
                            "/api/auth/verify-reset-otp",
                            "/api/auth/reset-password"
                    ).permitAll()
                    // Public read-only endpoints
                    .requestMatchers(HttpMethod.GET, "/api/departments", "/api/departments/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/contact").permitAll()
                    // Protected pages requiring login
                    .requestMatchers(
                            "/complaint.html", "/track.html", "/dashboard.html", "/profile.html"
                    ).authenticated()
                    // Admin-only page and APIs
                    .requestMatchers("/admin-dashboard.html").hasRole("ADMIN")
                    .requestMatchers("/api/admin/**").hasRole("ADMIN")
                    .requestMatchers("/api/complaints/admin/**").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.PUT, "/api/complaints/*/status").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/departments", "/api/departments/**").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.PUT, "/api/departments", "/api/departments/**").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.DELETE, "/api/departments", "/api/departments/**").hasRole("ADMIN")
                    // Everything else under /api requires authentication
                    .requestMatchers("/api/**").authenticated()
                    .anyRequest().permitAll())
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
