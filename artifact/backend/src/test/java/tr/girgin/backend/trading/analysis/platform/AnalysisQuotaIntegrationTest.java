package tr.girgin.backend.trading.analysis.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Permission;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Role;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Username;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.password.PasswordHasherPort;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.persistence.RoleRepositoryPort;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.outbound.persistence.UserRepositoryPort;
import tr.girgin.backend.trading.analysis.platform.library.persistence.TestDatabaseConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestDatabaseConfiguration.class)
class AnalysisQuotaIntegrationTest {

    private static final String QUOTA_PATH = "/api/me/analysis-quota";
    private static final Path HOME = TestPlatformHome.create();
    private static final Path RUNNER = HOME.resolve("runner.sh");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @SuppressWarnings("checkstyle:LineLength") // runner protocol lines in a fixture stay on one line
    private static final String SCRIPT = """
            #!/bin/sh
            if [ "$1" = "catalog" ]; then
            cat <<'JSON'
            {"upstream_version":"0.5.1","defaults":{"llm_provider":"deepseek","deep_think_llm":"deepseek-v4-pro","quick_think_llm":"deepseek-v4-flash"},"providers":[{"id":"deepseek","api_key_env":"DEEPSEEK_API_KEY","custom_model_allowed":true,"quick_models":[{"id":"deepseek-v4-flash","label":"DeepSeek V4 Flash"}],"deep_models":[{"id":"deepseek-v4-pro","label":"DeepSeek V4 Pro"}]}],"analysts":[{"id":"market","agent":"Market Analyst"}],"asset_types":["stock","crypto"]}
            JSON
            exit 0
            fi
            OUT="$5"
            line() { printf '{"v":1,"ts":"2026-09-29T10:00:0%sZ","run_id":"x","seq":%s,"type":"%s"%s}\\n' "$1" "$1" "$2" "$3" | tee -a "$OUT/events.jsonl"; }
            line 1 run_started ',"spec":{}'
            line 2 run_finished ',"status":"completed","report_dir":"/tmp"'
            """;

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepositoryPort userRepositoryPort;

    @Autowired
    private PasswordHasherPort passwordHasherPort;

    @Autowired
    private RoleRepositoryPort roleRepositoryPort;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws IOException {
        Files.writeString(RUNNER, SCRIPT);
        TestPlatformHome.register(registry, HOME, RUNNER);
        registry.add("platform.analysis.quota.default-day", () -> "1");
        registry.add("platform.analysis.quota.default-week", () -> "3");
        registry.add("platform.analysis.quota.default-month", () -> "10");
    }

    @BeforeEach
    void notShortBeforeMidnight() throws InterruptedException {
        Instant now = Instant.now();
        Instant midnight = now.atZone(ZoneOffset.UTC)
                .toLocalDate()
                .plusDays(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant();
        if (Duration.between(now, midnight).compareTo(Duration.ofMinutes(1)) < 0) {
            Thread.sleep(Duration.between(now, midnight).plusSeconds(1));
        }
    }

    @Test
    void aNewAnalystStartsOneRunAndTheSecondStartAndARerunAreRefusedWithTheWindowAndTheReset() throws Exception {
        TestSession analyst = analyst();
        assertThat(windows(analyst.send("GET", QUOTA_PATH, null))
                        .get(0)
                        .get("used")
                        .asInt())
                .isZero();

        HttpResponse<String> first = analyst.send("POST", "/api/analyses", body("QFIR"));
        assertThat(first.statusCode()).isEqualTo(201);
        String id = JSON.readTree(first.body()).get("id").asString();
        awaitCompleted(analyst, id);

        HttpResponse<String> second = analyst.send("POST", "/api/analyses", body("QSEC"));
        HttpResponse<String> rerun = analyst.send("POST", "/api/analyses/" + id + "/rerun", null);

        assertRefused(second);
        assertRefused(rerun);
        JsonNode quota = JSON.readTree(analyst.send("GET", QUOTA_PATH, null).body());
        assertThat(quota.get("unlimited").asBoolean()).isFalse();
        JsonNode day = quota.get("windows").get(0);
        assertThat(day.get("window").asString()).isEqualTo("DAY");
        assertThat(day.get("used").asInt()).isEqualTo(1);
        assertThat(day.get("limit").asInt()).isEqualTo(1);
        assertThat(Instant.parse(day.get("resetsAt").asString())).isAfter(Instant.now());
        assertThat(quota.get("windows").get(1).get("window").asString()).isEqualTo("WEEK");
        assertThat(quota.get("windows").get(2).get("limit").asInt()).isEqualTo(10);
    }

    @Test
    void afterAnAdminRaisedTheLimitsTheSameSessionStartsAgainAndTheDefaultRefusesAgain() throws Exception {
        String username = TestSession.createUser(userRepositoryPort, passwordHasherPort, true, RoleId.ANALYST);
        TestSession analyst = TestSession.anonymous(port);
        assertThat(analyst.login(username, TestSession.PASSWORD).statusCode()).isEqualTo(200);
        TestSession admin = TestSession.loggedIn(port, userRepositoryPort, passwordHasherPort, RoleId.ADMIN);
        String userId = userRepositoryPort
                .findByUsername(new Username(username))
                .orElseThrow()
                .id()
                .value();
        assertThat(analyst.send("POST", "/api/analyses", body("QRS1")).statusCode())
                .isEqualTo(201);
        assertRefused(analyst.send("POST", "/api/analyses", body("QRS2")));

        HttpResponse<String> raised = admin.send(
                "PATCH", "/api/users/" + userId, "{\"analysisLimits\":{\"day\":5,\"week\":20,\"month\":50}}");
        HttpResponse<String> second = analyst.send("POST", "/api/analyses", body("QRS3"));

        assertThat(raised.statusCode()).isEqualTo(200);
        assertThat(second.statusCode()).isEqualTo(201);
        assertThat(windows(analyst.send("GET", QUOTA_PATH, null))
                        .get(0)
                        .get("limit")
                        .asInt())
                .isEqualTo(5);

        assertThat(admin.send("PATCH", "/api/users/" + userId, "{\"analysisLimits\":{}}")
                        .statusCode())
                .isEqualTo(200);
        assertRefused(analyst.send("POST", "/api/analyses", body("QRS4")));
        assertThat(windows(analyst.send("GET", QUOTA_PATH, null))
                        .get(0)
                        .get("limit")
                        .asInt())
                .isEqualTo(1);
    }

    @Test
    void anAdminAndACustomRoleWithAnalysisUnlimitedAreNeverRefused() throws Exception {
        RoleId role = new RoleId(UUID.randomUUID().toString());
        roleRepositoryPort.save(new Role(
                role,
                "unlimited-" + role.value(),
                false,
                "runs without a limit",
                Set.of(Permission.ANALYSIS_RUN, Permission.ANALYSIS_READ, Permission.ANALYSIS_UNLIMITED),
                null));
        TestSession custom = TestSession.loggedIn(port, userRepositoryPort, passwordHasherPort, role);
        TestSession admin = TestSession.loggedIn(port, userRepositoryPort, passwordHasherPort, RoleId.ADMIN);

        for (TestSession session : new TestSession[] {admin, custom}) {
            for (int i = 0; i < 3; i++) {
                assertThat(session.send("POST", "/api/analyses", body("QU" + i + "X"))
                                .statusCode())
                        .isEqualTo(201);
            }
            JsonNode quota = JSON.readTree(session.send("GET", QUOTA_PATH, null).body());
            assertThat(quota.get("unlimited").asBoolean()).isTrue();
            assertThat(quota.get("windows")).isEmpty();
        }
    }

    private TestSession analyst() throws Exception {
        return TestSession.loggedIn(port, userRepositoryPort, passwordHasherPort, RoleId.ANALYST);
    }

    private static JsonNode windows(HttpResponse<String> response) throws Exception {
        assertThat(response.statusCode()).isEqualTo(200);
        return JSON.readTree(response.body()).get("windows");
    }

    private static void assertRefused(HttpResponse<String> response) throws Exception {
        assertThat(response.statusCode()).isEqualTo(429);
        JsonNode error = JSON.readTree(response.body());
        assertThat(error.get("errorCode").asString()).isEqualTo("analysis_quota_exceeded");
        assertThat(error.at("/params/window").asString()).isEqualTo("DAY");
        assertThat(error.at("/params/limit").asString()).isEqualTo("1");
        assertThat(Instant.parse(error.at("/params/resetsAt").asString()))
                .isAfter(Instant.now().minus(1, ChronoUnit.SECONDS));
    }

    private static String body(String ticker) {
        return """
                {"ticker":"%s","tradeDate":"2026-09-25","analysts":["MARKET"]}""".formatted(ticker);
    }

    private static void awaitCompleted(TestSession client, String id) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (System.nanoTime() < deadline) {
            JsonNode analysis = JSON.readTree(
                    client.send("GET", "/api/analyses/" + id, null).body());
            if (analysis.get("status").asString().equals("COMPLETED")) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Analysis " + id + " never completed");
    }
}
