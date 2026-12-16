package com.cashflow.entries.user;

import com.cashflow.entries.security.TokenIssuer;
import com.cashflow.entries.security.TokenIssuer.AccessToken;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AuthenticationController {
    private final UserLogin users;
    private final TokenIssuer tokens;

    AuthenticationController(UserLogin users, TokenIssuer tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    @PostMapping("/api/v1/user/login")
    ResponseEntity<AccessToken> login(@Valid @RequestBody LoginRequest request) {
        Account account = users.authenticate(request.login(), request.password());
        return tokenResponse(tokens.forUser(account));
    }

    @PostMapping("/internal/v1/auth/token")
    @SecurityRequirement(name = "serviceCredentials")
    ResponseEntity<AccessToken> issueServiceToken(Authentication authentication) {
        return tokenResponse(tokens.forService(authentication.getName()));
    }

    private static ResponseEntity<AccessToken> tokenResponse(AccessToken token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("Pragma", "no-cache").body(token);
    }

    record LoginRequest(@NotBlank String login, @NotBlank String password) {
    }
}
