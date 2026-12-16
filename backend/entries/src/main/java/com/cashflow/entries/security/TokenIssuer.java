package com.cashflow.entries.security;

import com.cashflow.entries.user.Account;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

@Component
public class TokenIssuer {
    static final String USER_AUDIENCE = "cash-flow-api";
    static final String SERVICE_AUDIENCE = "cash-flow-entries";
    static final String CLOSE_DAY = "financial-days:close";
    static final String READ_CLOSED_ENTRIES = "financial-entries:read-closed";
    static final String SERVICE_ACCOUNT = "consolidation";
    static final String USER_TYPE = "user";
    static final String SERVICE_TYPE = "service";
    static final String TOKEN_USE = "token_use";
    static final String PROFILE = "profile";
    private static final Duration VALIDITY = Duration.ofMinutes(15);

    private final JwtEncoder encoder;
    private final String issuer;
    private final Clock clock;

    TokenIssuer(JwtEncoder encoder, @Value("${entries.security.issuer}") String issuer, Clock clock) {
        this.encoder = encoder;
        this.issuer = issuer;
        this.clock = clock;
    }

    public AccessToken forUser(Account account) {
        return encode(claims(USER_AUDIENCE, account.id().toString(), USER_TYPE)
                .claim(PROFILE, account.profile()));
    }

    public AccessToken forService(String service) {
        return encode(claims(SERVICE_AUDIENCE, service, SERVICE_TYPE)
                .claim("scope", CLOSE_DAY + " " + READ_CLOSED_ENTRIES));
    }

    private JwtClaimsSet.Builder claims(String audience, String subject, String type) {
        Instant now = clock.instant();
        return JwtClaimsSet.builder().issuer(issuer).subject(subject).audience(List.of(audience))
                .issuedAt(now).expiresAt(now.plus(VALIDITY)).claim(TOKEN_USE, type);
    }

    private AccessToken encode(JwtClaimsSet.Builder claims) {
        var parameters = JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims.build());
        return new AccessToken(encoder.encode(parameters).getTokenValue(), "Bearer", VALIDITY.toSeconds());
    }

    public record AccessToken(String accessToken, String tokenType, long expiresIn) {
    }
}
