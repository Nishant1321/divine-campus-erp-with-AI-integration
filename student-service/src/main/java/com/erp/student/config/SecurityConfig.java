package com.erp.student.config;

import com.erp.common.security.JwtAuthenticationFilter;
import com.erp.common.security.RestSecurityExceptionHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestSecurityExceptionHandler securityExceptionHandler;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(securityExceptionHandler)
                        .accessDeniedHandler(securityExceptionHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        // SockJS uses /ws/info, /ws/*/websocket, xhr streams, etc.
                        .requestMatchers(
                                new AntPathRequestMatcher("/ws"),
                                new AntPathRequestMatcher("/ws/**")
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/students/**").hasAnyRole("SUPER_ADMIN", "TENANT_ADMIN", "USER")
                        .requestMatchers(HttpMethod.POST, "/api/students/**").hasAnyRole("SUPER_ADMIN", "TENANT_ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/students/**").hasAnyRole("SUPER_ADMIN", "TENANT_ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/students/**").hasAnyRole("SUPER_ADMIN", "TENANT_ADMIN")
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
