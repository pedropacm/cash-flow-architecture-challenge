package com.cashflow.consolidation.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class ScrapeSecurity {
    @Bean
    @Order(0)
    SecurityFilterChain scrapeSecurityChain(HttpSecurity http,
            @Value("${OBSERVABILITY_SCRAPE_PASSWORD_HASH:}") String passwordHash) throws Exception {
        http.securityMatcher("/actuator/prometheus")
                .csrf(csrf -> csrf.disable())
                .requestCache(cache -> cache.disable())
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        if (passwordHash.isBlank()) {
            return http.authorizeHttpRequests(requests -> requests.anyRequest().denyAll()).build();
        }
        if (!passwordHash.matches("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}")) {
            throw new IllegalArgumentException("The Prometheus credential must use a BCrypt hash");
        }
        var agent = User.withUsername("prometheus").password(passwordHash).authorities("metrics:scrape").build();
        var provider = new DaoAuthenticationProvider(new InMemoryUserDetailsManager(agent));
        provider.setPasswordEncoder(new BCryptPasswordEncoder());
        return http.authenticationManager(new ProviderManager(provider))
                .httpBasic(Customizer.withDefaults())
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, "/actuator/prometheus").hasAuthority("metrics:scrape")
                        .anyRequest().denyAll())
                .build();
    }
}
