package com.educationplatform.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
public class WebSecurity {
    @Bean
    SecurityFilterChain pages(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(r -> r
                        .requestMatchers("/", "/login", "/register", "/css/**", "/fonts/**", "/images/**", "/js/**",
                                "/error", "/401", "/403", "/404").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/student/**").hasRole("STUDENT")
                        .anyRequest().denyAll())
                .formLogin(f -> f.loginPage("/login").usernameParameter("login")
                        .defaultSuccessUrl("/", true).failureUrl("/login?error"))
                .logout(l -> l.logoutUrl("/logout").deleteCookies("KPSESSION").logoutSuccessUrl("/login"))
                .exceptionHandling(e -> e.accessDeniedPage("/403"))
                .build();
    }
}
