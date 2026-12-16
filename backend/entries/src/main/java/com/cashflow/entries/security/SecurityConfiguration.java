package com.cashflow.entries.security;

import static com.cashflow.entries.security.TokenIssuer.CLOSE_DAY;
import static com.cashflow.entries.security.TokenIssuer.PROFILE;
import static com.cashflow.entries.security.TokenIssuer.READ_CLOSED_ENTRIES;
import static com.cashflow.entries.security.TokenIssuer.SERVICE_ACCOUNT;
import static com.cashflow.entries.security.TokenIssuer.SERVICE_AUDIENCE;
import static com.cashflow.entries.security.TokenIssuer.SERVICE_TYPE;
import static com.cashflow.entries.security.TokenIssuer.TOKEN_USE;
import static com.cashflow.entries.security.TokenIssuer.USER_AUDIENCE;
import static com.cashflow.entries.security.TokenIssuer.USER_TYPE;

import com.cashflow.entries.web.ApiProblems;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.JWKSet;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.security.SecuritySchemes;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@SecuritySchemes({
    @SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT"),
    @SecurityScheme(name = "serviceCredentials", type = SecuritySchemeType.HTTP, scheme = "basic")
})
class SecurityConfiguration {
    private static final String REQUEST_TOKEN = "service:token";
    private static final Set<String> PROFILES = Set.of("FUNCIONARIO", "CONTADOR", "GESTOR");

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    JwtEncoder jwtEncoder(@Value("${entries.security.public-key}") Resource publicKey,
                          @Value("${entries.security.private-key}") Resource privateKey) throws IOException {
        try (var publicStream = publicKey.getInputStream(); var privateStream = privateKey.getInputStream()) {
            var key = new RSAKey.Builder(RsaKeyConverters.x509().convert(publicStream))
                    .privateKey(RsaKeyConverters.pkcs8().convert(privateStream)).build();
            return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        }
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${entries.security.public-key}") Resource publicKey,
                          @Value("${entries.security.issuer}") String issuer) throws IOException {
        try (var stream = publicKey.getInputStream()) {
            var decoder = NimbusJwtDecoder.withPublicKey(RsaKeyConverters.x509().convert(stream)).build();
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    new JwtTimestampValidator(Duration.ZERO), new JwtIssuerValidator(issuer),
                    SecurityConfiguration::validateIdentity));
            return decoder;
        }
    }

    private static OAuth2TokenValidatorResult validateIdentity(Jwt jwt) {
        String type = jwt.getClaimAsString(TOKEN_USE);
        String profile = jwt.getClaimAsString(PROFILE);
        List<String> audience = jwt.getAudience();
        boolean valid = audience != null && jwt.getExpiresAt() != null && (
                (USER_TYPE.equals(type) && audience.contains(USER_AUDIENCE) && uuid(jwt.getSubject())
                        && profile != null && PROFILES.contains(profile))
                || (SERVICE_TYPE.equals(type) && audience.contains(SERVICE_AUDIENCE)
                        && SERVICE_ACCOUNT.equals(jwt.getSubject())));
        return valid ? OAuth2TokenValidatorResult.success() :
                OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid token identity", null));
    }

    private static boolean uuid(String value) {
        try {
            return value != null && UUID.fromString(value).toString().equals(value);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        var converter = new JwtAuthenticationConverter();
        var scopes = new JwtGrantedAuthoritiesConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> USER_TYPE.equals(jwt.getClaimAsString(TOKEN_USE))
                ? List.of(new SimpleGrantedAuthority("ROLE_" + jwt.getClaimAsString(PROFILE)))
                : scopes.convert(jwt));
        return converter;
    }

    @Bean
    @Order(1)
    SecurityFilterChain tokenEndpoint(HttpSecurity http, ApiProblems problems, PasswordEncoder passwords,
            @Value("${entries.security.service-password-hash}") String serviceHash) throws Exception {
        if (!serviceHash.matches("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}")) {
            throw new IllegalArgumentException("A BCrypt hash is required for the service identity");
        }
        var account = User.withUsername(SERVICE_ACCOUNT).password(serviceHash).authorities(REQUEST_TOKEN).build();
        var provider = new DaoAuthenticationProvider(new InMemoryUserDetailsManager(account));
        provider.setPasswordEncoder(passwords);

        return stateless(http)
                .securityMatcher("/internal/v1/auth/token")
                .authenticationManager(new ProviderManager(provider))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.POST, "/internal/v1/auth/token").hasAuthority(REQUEST_TOKEN)
                        .anyRequest().denyAll())
                .httpBasic(basic -> basic.authenticationEntryPoint(problems.challenge("Basic realm=\"entries\"")))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(problems.challenge("Basic realm=\"entries\""))
                        .accessDeniedHandler(problems.forbidden()))
                .build();
    }

    @Bean
    SecurityFilterChain api(HttpSecurity http, ApiProblems problems) throws Exception {
        var challenge = problems.challenge("Bearer");
        return stateless(http)
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/v3/api-docs", "/v3/api-docs/**",
                                "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/user/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/financial-entry").hasAnyRole("FUNCIONARIO", "CONTADOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/financial-entry/{id}").hasAnyRole("FUNCIONARIO", "CONTADOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/financial-entries/{date}")
                        .hasAuthority("SCOPE_" + READ_CLOSED_ENTRIES)
                        .requestMatchers(HttpMethod.PUT, "/internal/v1/financial-days/{date}/closure")
                        .hasAuthority("SCOPE_" + CLOSE_DAY)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth.authenticationEntryPoint(challenge)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(challenge)
                        .accessDeniedHandler(problems.forbidden()))
                .build();
    }

    private static HttpSecurity stateless(HttpSecurity http) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .requestCache(cache -> cache.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    }
}
