package com.cashflow.consolidation.balance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = {
    "consolidation.scheduler-enabled=false",
    "consolidation.first-retry-delay=0ms",
    "consolidation.second-retry-delay=0ms"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Testcontainers
class ConsolidationIT {
    private static final LocalDate START = LocalDate.of(2020, 1, 1);
    private static final LocalDate SECOND = START.plusDays(1);
    private static final LocalDate THIRD = START.plusDays(2);
    private static final LocalDate TODAY = START.plusDays(3);
    private static final String SERVICE_PASSWORD = UUID.randomUUID().toString();
    private static final String SERVICE_TOKEN = UUID.randomUUID().toString();
    private static final String REPORT_URL = "/api/v1/financial-balance/report";
    private static final EntriesStub ENTRIES = new EntriesStub();
    private static NimbusJwtEncoder encoder;

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17.7-bookworm")
            .withPassword(UUID.randomUUID().toString());

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry properties) throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var keys = generator.generateKeyPair();
        var publicKey = (RSAPublicKey) keys.getPublic();
        var jwk = new RSAKey.Builder(publicKey).privateKey(keys.getPrivate()).build();
        encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
        var file = Files.createTempFile("reports-public-key-", ".pem");
        file.toFile().deleteOnExit();
        String pem = Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(publicKey.getEncoded());
        Files.writeString(file, "-----BEGIN PUBLIC KEY-----\n" + pem + "\n-----END PUBLIC KEY-----\n");
        properties.add("DB_URL", POSTGRES::getJdbcUrl);
        properties.add("DB_USER", POSTGRES::getUsername);
        properties.add("DB_PASSWORD", POSTGRES::getPassword);
        properties.add("FINANCIAL_START_DATE", START::toString);
        properties.add("ENTRIES_JWT_PUBLIC_KEY", () -> file.toUri().toString());
        properties.add("ENTRIES_SERVICE_PASSWORD", () -> SERVICE_PASSWORD);
        properties.add("ENTRIES_BASE_URL", ENTRIES::url);
    }

    @AfterAll
    static void stopEntriesStub() {
        ENTRIES.stop();
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired ObjectMapper json;
    @Autowired FinancialCalendar calendar;
    @Autowired EntriesClient client;
    @Autowired ConsolidationRunner runner;
    @Autowired BalanceWriter writer;
    @Autowired BalanceStore store;
    @MockitoBean Clock clock;

    @BeforeEach
    void reset() {
        when(clock.instant()).thenReturn(Instant.parse("2020-01-04T03:00:00Z"));
        ENTRIES.reset();
        jdbc.sql("ALTER TABLE daily_balance DISABLE TRIGGER keep_daily_balance_immutable").update();
        try {
            jdbc.sql("TRUNCATE daily_balance, consolidation_divergence").update();
        } finally {
            jdbc.sql("ALTER TABLE daily_balance ENABLE TRIGGER keep_daily_balance_immutable").update();
        }
        jdbc.sql("UPDATE consolidation_progress SET next_date = start_date").update();
    }

    @Test
    void recoversInOrderAndReportsPersistedBalancesEvenWithEntriesOffline() throws Exception {
        ENTRIES.movements.put(START, movement(START, "9007199254740993.00001", "CREDITO"));
        ENTRIES.movements.put(THIRD, movement(THIRD, "-9007199254740992.00000", "DEBITO"));
        runner.recover();
        assertThat(ENTRIES.calls).containsExactly("token", "close:" + START, "read:" + START,
                "token", "close:" + SECOND, "read:" + SECOND, "token", "close:" + THIRD, "read:" + THIRD);
        assertThat(store.pendingDate()).contains(TODAY);
        assertThat(store.find(START).orElseThrow().previousBalance()).isEqualByComparingTo("0");
        assertThat(store.find(SECOND).orElseThrow().balance()).isEqualByComparingTo("9007199254740993.00001");
        assertThat(store.find(THIRD).orElseThrow().balance()).isEqualByComparingTo("1.00001");

        ENTRIES.closureFailures.set(99);
        int calls = ENTRIES.calls.size();
        runner.recover();
        mvc.perform(get(REPORT_URL + "/d1").header("Authorization", bearer("GESTOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.date").value(THIRD.toString()))
                .andExpect(jsonPath("$.balance").value(1.00001));
        mvc.perform(get(REPORT_URL + "/period").param("startDate", START.toString()).param("endDate", THIRD.toString())
                        .header("Authorization", bearer("CONTADOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[1].date").value(SECOND.toString()));
        assertThat(ENTRIES.calls).hasSize(calls);
    }

    @Test
    void leavesTheDatePendingAfterExhaustingRetriesAndRecoversOnNextRun() {
        ENTRIES.closureFailures.set(3);
        runner.recover();

        assertThat(ENTRIES.calls).containsExactly("token", "close:" + START, "token", "close:" + START,
                "token", "close:" + START);
        assertThat(store.pendingDate()).contains(START);
        assertThat(store.find(START)).isEmpty();

        ENTRIES.calls.clear();
        runner.recover();
        assertThat(store.pendingDate()).contains(TODAY);
        assertThat(ENTRIES.calls).startsWith("token", "close:" + START, "read:" + START);
    }

    @Test
    void revalidatesAnExistingBalanceWithoutDuplicatingOrChangingIt() {
        UUID preexisting = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO daily_balance VALUES (:id, :date, 0, 12.3400, -2.3, 10.0400)
                """).param("id", preexisting).param("date", START).update();
        var totals = new DailyTotals(new BigDecimal("12.34"), new BigDecimal("-2.30"));
        assertThat(writer.persist(START, totals)).isEqualTo(BalanceWriter.Result.VERIFIED);
        assertThat(writer.persist(START, totals)).isEqualTo(BalanceWriter.Result.VERIFIED);
        assertThat(store.pendingDate()).contains(SECOND);
        assertThat(store.find(START).orElseThrow().id()).isEqualTo(preexisting);
        assertThat(jdbc.sql("SELECT count(*) FROM daily_balance").query(Integer.class).single()).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.sql("UPDATE daily_balance SET balance = 0").update())
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void persistsDivergenceAndBlocksLaterDatesAcrossRunnerInstances() throws Exception {
        jdbc.sql("INSERT INTO daily_balance VALUES (:id, :date, 0, 9, 0, 9)")
                .param("id", UUID.randomUUID()).param("date", START).update();
        runner.recover();

        assertThat(store.find(START).orElseThrow().balance()).isEqualByComparingTo("9");
        assertThat(store.find(SECOND)).isEmpty();
        assertThat(store.pendingDate()).isEmpty();
        assertThat(jdbc.sql("SELECT expected ->> 'balance' FROM consolidation_divergence").query(String.class).single())
                .isEqualTo("0");
        assertThat(jdbc.sql("SELECT actual ->> 'balance' FROM consolidation_divergence").query(String.class).single())
                .isEqualTo("9");
        int calls = ENTRIES.calls.size();
        var reloadedStore = new BalanceStore(jdbc, json, calendar);
        var restarted = new ConsolidationRunner(calendar, reloadedStore, writer, client, Duration.ZERO, Duration.ZERO);
        restarted.recover();
        assertThat(ENTRIES.calls).hasSize(calls);
        assertThat(writer.persist(SECOND, new DailyTotals(BigDecimal.ZERO, BigDecimal.ZERO)))
                .isEqualTo(BalanceWriter.Result.BLOCKED);
        mvc.perform(get(REPORT_URL + "/period").param("startDate", START.toString()).param("endDate", THIRD.toString())
                .header("Authorization", bearer("GESTOR"))).andExpect(status().isNoContent());
    }

    @Test
    void refusesAChangedCalendarAfterStartup() {
        var changedStart = new FinancialCalendar(SECOND.toString(), calendar.zone().getId(), clock);
        var changedZone = new FinancialCalendar(START.toString(), "UTC", clock);
        assertThatThrownBy(() -> new BalanceStore(jdbc, json, changedStart)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new BalanceStore(jdbc, json, changedZone)).isInstanceOf(IllegalStateException.class);
        assertThat(store.pendingDate()).contains(START);
    }

    @Test
    void describesReportResponsesInOpenApi() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + REPORT_URL + "/d1'].get.responses['200'].content['application/json'].schema").exists())
                .andExpect(jsonPath("$.paths['" + REPORT_URL + "/d1'].get.responses['404'].content['application/problem+json'].schema").exists())
                .andExpect(jsonPath("$.paths['" + REPORT_URL + "/period'].get.responses['200'].content['application/json'].schema").exists())
                .andExpect(jsonPath("$.paths['" + REPORT_URL + "/period'].get.responses['204'].content").doesNotExist());
    }

    @Test
    void enforcesLocalSignatureIssuerAudienceExpiryAndReportRoles() throws Exception {
        mvc.perform(get(REPORT_URL + "/d1")).andExpect(status().isUnauthorized());
        mvc.perform(get(REPORT_URL + "/d1").header("Authorization", bearer("FUNCIONARIO")))
                .andExpect(status().isForbidden());
        mvc.perform(get(REPORT_URL + "/d1").header("Authorization", bearer("GESTOR")))
                .andExpect(status().isNotFound());
        var future = Instant.now().plusSeconds(60);
        String token = signed("cash-flow-entries", "cash-flow-api", "user", future, "GESTOR");
        String[] sections = token.split("\\.");
        String modifiedSignature = (sections[2].charAt(0) == 'A' ? 'B' : 'A') + sections[2].substring(1);
        for (String invalid : List.of(sections[0] + "." + sections[1] + "." + modifiedSignature,
                signed("foreign", "cash-flow-api", "user", future, "GESTOR"),
                signed("cash-flow-entries", "cash-flow-entries", "service", future, "GESTOR"),
                signed("cash-flow-entries", "cash-flow-api", "user", Instant.now().minusSeconds(1), "GESTOR"))) {
            mvc.perform(get(REPORT_URL + "/d1").header("Authorization", "Bearer " + invalid))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(get(REPORT_URL + "/period").param("startDate", THIRD.toString()).param("endDate", START.toString())
                        .header("Authorization", bearer("CONTADOR")))
                .andExpect(status().isBadRequest());
        assertThat(ENTRIES.calls).isEmpty();
    }

    private static String bearer(String profile) {
        return "Bearer " + signed("cash-flow-entries", "cash-flow-api", "user", Instant.now().plusSeconds(60), profile);
    }

    private static String signed(String issuer, String audience, String tokenUse, Instant expiresAt, String profile) {
        var claims = JwtClaimsSet.builder().issuer(issuer).subject(UUID.randomUUID().toString()).audience(List.of(audience))
                .expiresAt(expiresAt).claim("token_use", tokenUse).claim("profile", profile).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }

    private static String movement(LocalDate date, String value, String nature) {
        return """
                [{"id":"%s","date":"%s","value":%s,"nature":"%s"}]
                """.formatted(UUID.randomUUID(), date, value, nature);
    }

    private static final class EntriesStub {
        final List<String> calls = new CopyOnWriteArrayList<>();
        final AtomicInteger closureFailures = new AtomicInteger();
        final Map<LocalDate, String> movements = new ConcurrentHashMap<>();
        private final HttpServer server;

        EntriesStub() {
            try {
                server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
                server.createContext("/", this::handle);
                server.start();
            } catch (IOException error) {
                throw new IllegalStateException(error);
            }
        }

        String url() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        void stop() {
            server.stop(0);
        }

        void reset() {
            calls.clear();
            closureFailures.set(0);
            movements.clear();
        }

        private void handle(HttpExchange request) throws IOException {
            String path = request.getRequestURI().getPath();
            String method = request.getRequestMethod();
            var headers = request.getRequestHeaders();
            if (!(START + "@America/Sao_Paulo").equals(headers.getFirst("X-Financial-Calendar"))
                    || headers.getFirst("X-Correlation-ID") == null) {
                send(request, 400, "{}");
                return;
            }
            if (path.equals("/internal/v1/auth/token") && method.equals("POST")) {
                calls.add("token");
                String basic = "Basic " + Base64.getEncoder().encodeToString(
                        ("consolidation:" + SERVICE_PASSWORD).getBytes(StandardCharsets.UTF_8));
                if (!basic.equals(headers.getFirst("Authorization"))) {
                    send(request, 401, "{}");
                } else {
                    send(request, 200, "{\"tokenType\":\"Bearer\",\"accessToken\":\"" + SERVICE_TOKEN + "\"}");
                }
                return;
            }
            if (!("Bearer " + SERVICE_TOKEN).equals(headers.getFirst("Authorization"))) {
                send(request, 401, "{}");
                return;
            }
            if (path.startsWith("/internal/v1/financial-days/") && method.equals("PUT")) {
                LocalDate date = LocalDate.parse(path.split("/")[4]);
                calls.add("close:" + date);
                if (closureFailures.getAndUpdate(remaining -> Math.max(0, remaining - 1)) > 0) {
                    send(request, 503, "{}");
                } else {
                    send(request, 200, """
                            {"date":"%s","status":"CLOSED","closed_at":"2020-01-04T03:00:00Z"}
                            """.formatted(date));
                }
                return;
            }
            if (path.startsWith("/api/v1/financial-entries/") && method.equals("GET")) {
                LocalDate date = LocalDate.parse(path.split("/")[4]);
                calls.add("read:" + date);
                send(request, 200, movements.getOrDefault(date, "[]"));
                return;
            }
            send(request, 404, "{}");
        }

        private static void send(HttpExchange request, int status, String body) throws IOException {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            request.getResponseHeaders().set("Content-Type", "application/json");
            request.sendResponseHeaders(status, bytes.length);
            try (var stream = request.getResponseBody()) {
                stream.write(bytes);
            }
        }
    }
}
