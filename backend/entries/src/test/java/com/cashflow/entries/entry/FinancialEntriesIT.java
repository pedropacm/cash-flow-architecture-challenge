package com.cashflow.entries.entry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Testcontainers
class FinancialEntriesIT {
    private static final String WORKSPACE_PASSWORD = UUID.randomUUID().toString();
    private static final String RUNTIME_PASSWORD = UUID.randomUUID().toString();
    private static final String SERVICE_PASSWORD = UUID.randomUUID().toString();
    private static final String USER_PASSWORD = UUID.randomUUID().toString();
    private static final UUID EMPLOYEE = UUID.randomUUID();
    private static final UUID ACCOUNTANT = UUID.randomUUID();
    private static final UUID MANAGER = UUID.randomUUID();
    private static final ZoneId FINANCIAL_ZONE = ZoneId.of("America/Sao_Paulo");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17.7-bookworm")
            .withPassword(WORKSPACE_PASSWORD);

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry properties) throws Exception {
        try (var connection = ownerConnection(); var statement = connection.createStatement()) {
            statement.execute("CREATE ROLE entries_app LOGIN PASSWORD '" + RUNTIME_PASSWORD + "'");
        }
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var keys = generator.generateKeyPair();
        properties.add("DB_URL", POSTGRES::getJdbcUrl);
        properties.add("DB_USER", () -> "entries_app");
        properties.add("DB_PASSWORD", () -> RUNTIME_PASSWORD);
        properties.add("ENTRIES_MIGRATION_USER", POSTGRES::getUsername);
        properties.add("ENTRIES_MIGRATION_PASSWORD", POSTGRES::getPassword);
        String privateKey = writeKey("PRIVATE KEY", keys.getPrivate().getEncoded());
        String publicKey = writeKey("PUBLIC KEY", keys.getPublic().getEncoded());
        properties.add("ENTRIES_JWT_PRIVATE_KEY", () -> privateKey);
        properties.add("ENTRIES_JWT_PUBLIC_KEY", () -> publicKey);
        String hash = new BCryptPasswordEncoder().encode(SERVICE_PASSWORD);
        properties.add("ENTRIES_SERVICE_PASSWORD_HASH", () -> hash);
        properties.add("entries.lock-timeout", () -> "1s");
        properties.add("FINANCIAL_START_DATE", () -> "2020-01-01");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EntryService entries;
    @Autowired JwtEncoder encoder;
    @Autowired PlatformTransactionManager transactionManager;
    @MockitoBean Clock clock;

    @BeforeEach
    void ensureAccounts() throws Exception {
        when(clock.instant()).thenAnswer(invocation -> Instant.now());
        String hash = new BCryptPasswordEncoder().encode(USER_PASSWORD);
        try (var connection = ownerConnection(); var statement = connection.prepareStatement("""
                INSERT INTO user_account (id, name, email, login, password_hash, role)
                VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (id) DO NOTHING
                """)) {
            for (var account : List.of(
                    new TestAccount(EMPLOYEE, "employee", "EMPLOYEE"),
                    new TestAccount(ACCOUNTANT, "accountant", "ACCOUNTANT"),
                    new TestAccount(MANAGER, "manager", "MANAGER"))) {
                statement.setObject(1, account.id());
                statement.setString(2, account.login());
                statement.setString(3, account.login() + "@example.test");
                statement.setString(4, account.login());
                statement.setString(5, hash);
                statement.setString(6, account.role());
                statement.executeUpdate();
            }
        }
    }

    @Test
    void exposesOpenApiForImplementedRoutes() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/financial-entry'].post.responses['201'].content['application/json'].schema").exists())
                .andExpect(jsonPath("$.paths['/internal/v1/financial-days/{date}/closure'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/financial-entries/{date}'].get.responses['200'].content['application/json'].schema").exists())
                .andExpect(jsonPath("$.paths['/api/v1/financial-entries/{date}'].get.responses['409'].content['application/problem+json'].schema").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    @Test
    void createsExactCreditAndDebitWithServerOwnedIdentityAndTimestamp() throws Exception {
        String token = userToken("employee");
        var date = today().plusDays(1);
        String request = """
                {"date":"%s","value":9007199254740993.123456789,"nature":"CREDITO","description":"Venda",
                 "user":"%s","creation_date":"2000-01-01T00:00:00Z"}
                """.formatted(date, MANAGER);
        var created = body(create(token, UUID.randomUUID().toString(), request)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.user").value(EMPLOYEE.toString()))
                .andExpect(jsonPath("$.nature").value("CREDITO")));
        Instant timestamp = Instant.parse(created.get("creation_date").asText());
        assertThat(timestamp).isBetween(Instant.now().minusSeconds(10), Instant.now().plusSeconds(1));
        String id = created.get("id").asText();
        var fetched = mvc.perform(get("/api/v1/financial-entry/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(fetched).contains("9007199254740993.123456789");
        mvc.perform(get("/api/v1/financial-entry/" + id).header("Authorization", bearer(userToken("accountant"))))
                .andExpect(status().isNotFound());

        create(token, UUID.randomUUID().toString(), request(date, "-1.001", "DEBITO"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.value").value(-1.001));
    }

    @Test
    void rejectsInvalidInputsAndRetroactiveEntries() throws Exception {
        String token = userToken("employee");
        String key = UUID.randomUUID().toString();
        create(token, key, request(today(), "0", "CREDITO")).andExpect(status().isBadRequest());
        create(token, key, request(today(), "1", "DEBITO")).andExpect(status().isBadRequest());
        create(token, key, request(today(), "1", "CREDIT")).andExpect(status().isBadRequest());
        create(token, key, "{\"description\":\" \"}").andExpect(status().isBadRequest());
        create(token, key, request(today().minusDays(1), "1", "CREDITO"))
                .andExpect(status().isConflict()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        create(token, key, request(today(), "1", "CREDITO")).andExpect(status().isCreated());
    }

    @Test
    void replaysEntriesAndRejectsKeyReuseWithDifferentPayloadOrDate() throws Exception {
        String token = userToken("employee");
        String key = UUID.randomUUID().toString();
        LocalDate date = today().plusDays(1);
        var first = body(create(token, key, request(date, "1.000", "CREDITO")).andExpect(status().isCreated()));
        create(token, key, request(date, "1.0", "CREDITO")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(first.get("id").asText()));
        create(token, key, request(date, "2", "CREDITO")).andExpect(status().isConflict());
        create(token, key, request(date.plusDays(1), "1", "CREDITO")).andExpect(status().isConflict());
        create(userToken("accountant"), key, request(date, "1", "CREDITO")).andExpect(status().isCreated());
    }

    @Test
    void concurrentCreationWithTheSameKeyReturnsOnePersistedEntry() throws Exception {
        LocalDate date = today().plusYears(2);
        String key = UUID.randomUUID().toString();
        var input = new CreateEntryRequest(date, new BigDecimal("1.12345"), EntryNature.CREDIT, "Venda");
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            java.util.concurrent.Callable<FinancialEntry> create = () -> {
                ready.countDown();
                assertThat(start.await(3, TimeUnit.SECONDS)).isTrue();
                return entries.create(EMPLOYEE, key, input);
            };
            var first = executor.submit(create);
            var second = executor.submit(create);
            assertThat(ready.await(3, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(first.get(5, TimeUnit.SECONDS).id()).isEqualTo(second.get(5, TimeUnit.SECONDS).id());
        }
        try (var connection = ownerConnection(); var query = connection.prepareStatement(
                "SELECT count(*) FROM financial_entry WHERE user_id = ? AND idempotency_key = ?")) {
            query.setObject(1, EMPLOYEE);
            query.setString(2, key);
            try (var rows = query.executeQuery()) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt(1)).isEqualTo(1);
            }
        }
    }

    @Test
    void enforcesLoginRolesAndServiceScopes() throws Exception {
        mvc.perform(post("/api/v1/user/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credentials("employee", UUID.randomUUID().toString())))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/internal/v1/auth/token").header("Authorization", basic("employee", USER_PASSWORD)))
                .andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate", "Basic realm=\"entries\""));
        mvc.perform(post("/internal/v1/auth/token")).andExpect(status().isUnauthorized());
        String manager = userToken("manager");
        String employee = userToken("employee");
        String service = serviceToken();
        var yesterday = today().minusDays(1);
        create(manager, "manager", request(today(), "1", "CREDITO")).andExpect(status().isForbidden());
        create(service, "service", request(today(), "1", "CREDITO")).andExpect(status().isForbidden());
        close(employee, yesterday).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/financial-entries/" + yesterday).header("Authorization", bearer(employee)))
                .andExpect(status().isForbidden());
        String readOnly = signed("cash-flow-entries", "cash-flow-entries", "service", "consolidation",
                Instant.now().plusSeconds(60), "financial-entries:read-closed");
        close(readOnly, yesterday).andExpect(status().isForbidden());
    }

    @Test
    void rejectsInvalidJwtAndValidatesIssuerAudienceAndExpiry() throws Exception {
        Instant now = Instant.now();
        String valid = userToken("employee");
        String[] sections = valid.split("\\.");
        String tampered = sections[0] + "." + sections[1] + "." +
                (sections[2].charAt(0) == 'A' ? 'B' : 'A') + sections[2].substring(1);
        for (String token : List.of(tampered,
                signed("cash-flow-entries", "wrong-audience", "user", EMPLOYEE.toString(), now.plusSeconds(60), ""),
                signed("unknown", "cash-flow-api", "user", EMPLOYEE.toString(), now.plusSeconds(60), ""),
                signed("cash-flow-entries", "cash-flow-api", "user", EMPLOYEE.toString(), now.minusSeconds(1), ""))) {
            create(token, "invalid", request(today(), "1", "CREDITO"))
                    .andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate", "Bearer"));
        }
    }

    @Test
    void closesEmptyDayIdempotentlyAndRejectsReadingOpenDay() throws Exception {
        String token = serviceToken();
        var date = today().minusYears(1);
        close(token, today()).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/financial-entries/" + date).header("Authorization", bearer(token)))
                .andExpect(status().isConflict());
        var closed = body(close(token, date).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED")));
        close(token, date).andExpect(status().isOk()).andExpect(jsonPath("$.closed_at").value(closed.get("closed_at").asText()));
        mvc.perform(get("/api/v1/financial-entries/" + date).header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void rejectsMismatchedCalendarBeforeClosingTheDay() throws Exception {
        String token = serviceToken();
        LocalDate date = today().minusYears(2);
        mvc.perform(put("/internal/v1/financial-days/" + date + "/closure").header("Authorization", bearer(token))
                        .header("X-Financial-Calendar", "2020-01-02@America/Sao_Paulo"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/financial-entries/" + date)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict());
    }

    @Test
    void runtimeRoleCannotUpdateDeleteOrTruncateFinancialEntries() throws Exception {
        try (var connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "entries_app", RUNTIME_PASSWORD);
             var statement = connection.createStatement()) {
            for (String sql : List.of("UPDATE financial_entry SET value = 1",
                    "DELETE FROM financial_entry", "TRUNCATE financial_entry")) {
                assertThatThrownBy(() -> statement.execute(sql)).isInstanceOfSatisfying(SQLException.class,
                        error -> assertThat(error.getSQLState()).isEqualTo("42501"));
            }
        }
    }

    @Test
    void closureWaitsForAdmittedEntryWithoutBlockingAnotherDay() throws Exception {
        var date = today().plusYears(1);
        try (var connection = ownerConnection(); var sql = connection.prepareStatement(
                "INSERT INTO financial_day (date) VALUES (?)")) {
            sql.setObject(1, date);
            sql.executeUpdate();
        }

        when(clock.instant()).thenReturn(date.atTime(23, 59).atZone(FINANCIAL_ZONE).toInstant());
        var request = new CreateEntryRequest(date, new BigDecimal("55.15"), EntryNature.CREDIT, "Venda");
        var admitted = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var pending = executor.submit(() -> new TransactionTemplate(transactionManager).execute(transaction -> {
                FinancialEntry entry = entries.create(EMPLOYEE, "admitted", request);
                admitted.countDown();
                try {
                    assertThat(release.await(5, TimeUnit.SECONDS)).isTrue();
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(error);
                }
                return entry;
            }));
            try {
                assertThat(admitted.await(3, TimeUnit.SECONDS)).isTrue();
                when(clock.instant()).thenReturn(date.plusDays(1).atStartOfDay(FINANCIAL_ZONE).toInstant());
                var closing = executor.submit(() -> entries.close(date));
                await().pollInterval(Duration.ofMillis(20)).atMost(Duration.ofMillis(850))
                        .until(FinancialEntriesIT::closureWaitingForLock);
                var nextDay = new CreateEntryRequest(date.plusDays(1), BigDecimal.ONE, EntryNature.CREDIT, "Venda");
                entries.create(EMPLOYEE, "different-day", nextDay);
                assertThat(closing.isDone()).isFalse();
                release.countDown();
                FinancialEntry entry = pending.get(4, TimeUnit.SECONDS);
                assertThat(closing.get(4, TimeUnit.SECONDS).isClosed()).isTrue();
                assertThat(entries.findClosedDayEntries(date)).containsExactly(entry);
                assertThat(entries.create(EMPLOYEE, "admitted", request)).isEqualTo(entry);
                assertThatThrownBy(() -> entries.create(EMPLOYEE, "late", request))
                        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
            } finally {
                release.countDown();
            }
        }
    }

    @Test
    void lockTimeoutReturnsRetryableProblemAndLeavesIdempotencyKeyAvailable() throws Exception {
        String token = userToken("employee");
        LocalDate date = today().plusYears(3);
        try (var owner = ownerConnection(); var query = owner.prepareStatement(
                "INSERT INTO financial_day (date) VALUES (?)")) {
            query.setObject(1, date);
            query.executeUpdate();
        }
        try (var blocker = ownerConnection(); var query = blocker.prepareStatement(
                "SELECT date FROM financial_day WHERE date = ? FOR UPDATE")) {
            blocker.setAutoCommit(false);
            query.setObject(1, date);
            query.executeQuery().close();
            create(token, "lock-timeout", request(date, "1", "CREDITO"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
            blocker.rollback();
        }
        create(token, "lock-timeout", request(date, "1", "CREDITO")).andExpect(status().isCreated());
    }

    private static boolean closureWaitingForLock() throws SQLException {
        try (var connection = ownerConnection(); var query = connection.createStatement();
             var result = query.executeQuery("""
                     SELECT EXISTS (SELECT 1 FROM pg_stat_activity
                         WHERE wait_event_type = 'Lock' AND query LIKE '%financial_day%FOR UPDATE%')
                     """)) {
            result.next();
            return result.getBoolean(1);
        }
    }

    private String userToken(String username) throws Exception {
        return body(mvc.perform(post("/api/v1/user/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(username, USER_PASSWORD))).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.expiresIn").value(900))).get("accessToken").asText();
    }

    private String serviceToken() throws Exception {
        return body(mvc.perform(post("/internal/v1/auth/token")
                        .header("Authorization", basic("consolidation", SERVICE_PASSWORD))).andExpect(status().isOk()))
                .get("accessToken").asText();
    }

    private String credentials(String user, String password) throws Exception {
        return json.createObjectNode().put("login", user).put("password", password).toString();
    }

    private String signed(String issuer, String audience, String type, String subject, Instant expiresAt, String scope) {
        var claims = JwtClaimsSet.builder().issuer(issuer).audience(List.of(audience)).subject(subject)
                .claim("token_use", type).claim("profile", "FUNCIONARIO").claim("scope", scope).expiresAt(expiresAt)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }

    private ResultActions close(String token, LocalDate date) throws Exception {
        return mvc.perform(put("/internal/v1/financial-days/" + date + "/closure").header("Authorization", bearer(token)));
    }

    private ResultActions create(String token, String key, String request) throws Exception {
        return mvc.perform(post("/api/v1/financial-entry").header("Authorization", bearer(token))
                .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON).content(request));
    }

    private JsonNode body(ResultActions request) throws Exception {
        return json.readTree(request.andReturn().getResponse().getContentAsByteArray());
    }

    private static String request(LocalDate date, String value, String nature) {
        return """
                {"date":"%s","value":%s,"nature":"%s","description":"Venda"}
                """.formatted(date, value, nature);
    }

    private static LocalDate today() {
        return LocalDate.now(FINANCIAL_ZONE);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static String basic(String username, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    private static String writeKey(String type, byte[] key) throws Exception {
        Path file = Files.createTempFile("entries-test-", ".pem");
        file.toFile().deleteOnExit();
        String encoded = Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(key);
        Files.writeString(file, "-----BEGIN " + type + "-----\n" + encoded + "\n-----END " + type + "-----\n");
        return file.toUri().toString();
    }

    private static Connection ownerConnection() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private record TestAccount(UUID id, String login, String role) {
    }
}
