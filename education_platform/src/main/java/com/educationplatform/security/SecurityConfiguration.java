package com.educationplatform.security;

import com.educationplatform.dto.Credentials;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder() {
            @Override
            public boolean matches(CharSequence rawPassword, String encodedPassword) {
                // Reject input outside the BCrypt limit before hashing.
                return rawPassword != null && Credentials.isPasswordValid(rawPassword.toString())
                        && super.matches(rawPassword, encodedPassword);
            }
        };
    }

    @Bean
    @org.springframework.core.annotation.Order(1)
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityErrors errors) throws Exception {
        CookieCsrfTokenRepository csrfTokens = new CookieCsrfTokenRepository();
        csrfTokens.setCookieCustomizer(cookie -> cookie.sameSite("Lax"));

        return http.securityMatcher("/api/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/v3/api-docs.yaml")
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(form -> form.loginPage("/login")
                        .loginProcessingUrl("/api/v1/auth/login")
                        .usernameParameter("login")
                        .successHandler((request, response, auth) -> response.setStatus(204))
                        .failureHandler(errors::unauthorized))
                .logout(logout -> logout.logoutUrl("/api/v1/auth/logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("KPSESSION")
                        .logoutSuccessHandler((request, response, auth) -> response.setStatus(204)))
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens))
                .httpBasic(basic -> basic.authenticationEntryPoint(errors::unauthorized))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(errors::unauthorized)
                        .accessDeniedHandler(errors::forbidden))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml",
                                "/api/v1/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/me").authenticated()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/courses", "/api/v1/courses/{courseId}",
                                "/api/v1/lessons/{lessonId}", "/api/v1/me/attempts",
                                "/api/v1/me/courses/{courseId}/progress").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.POST, "/api/v1/tasks/{taskId}/attempts").hasRole("STUDENT")
                        .anyRequest().denyAll())
                .build();
    }
}
