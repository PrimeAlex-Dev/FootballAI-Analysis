package com.alexstudio.ai;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
@ActiveProfiles("test")
class UserApiTests {
    @LocalServerPort
    private int port;

    @Test
    void newPasswordRulesApplyOnlyWhenSettingPassword() throws Exception {
        String name = "qa" + UUID.randomUUID().toString().replace("-", "");
        for (String password : new String[]{"Abc12", "Abc1234567890", "abcdef", "123456", "!!!!!!"}) {
            assertThat(call("POST", "/api/auth/register",
                    "{\"username\":\"" + name + "\",\"password\":\"" + password + "\"}", null).statusCode())
                    .as(password).isEqualTo(400);
        }
        HttpResponse<String> created = call("POST", "/api/auth/register",
                "{\"username\":\"" + name + "\",\"password\":\"abc123!\"}", null);
        assertThat(created.statusCode()).isEqualTo(201);
        long id = ((Number) JsonPath.read(created.body(), "$.id")).longValue();
        try {
            assertThat(call("POST", "/api/auth/login", "{\"username\":\"" + name + "\",\"password\":\"abc123!\"}", null)
                    .statusCode()).isEqualTo(200);
        } finally {
            call("DELETE", "/api/admin/users/" + id, null, TestAuth.bearer(port).substring(7));
        }
    }

    @Test
    void registrationLoginPermissionsAndBlock() throws Exception {
        assertThat(call("GET", "/api/public/matches", null, null).statusCode()).isEqualTo(401);
        assertThat(call("GET", "/api/admin/users", null, null).statusCode()).isEqualTo(401);
        String name = "qa" + UUID.randomUUID().toString().replace("-", "");
        String body = "{\"username\":\"" + name + "\",\"password\":\"Strong123\",\"role\":\"ADMIN\"}";
        HttpResponse<String> registered = call("POST", "/api/auth/register", body, null);
        assertThat(registered.statusCode()).isEqualTo(201);
        assertThat(JsonPath.<String>read(registered.body(), "$.role")).isEqualTo("CUSTOMER");
        assertThat(registered.body()).doesNotContain("passwordHash", "password_hash");
        long id = ((Number) JsonPath.read(registered.body(), "$.id")).longValue();
        try {
            assertThat(call("POST", "/api/auth/register", body, null).statusCode()).isEqualTo(409);
            assertThat(call("POST", "/api/auth/login",
                    "{\"username\":\"" + name + "\",\"password\":\"wrong-password\"}", null).statusCode())
                    .isEqualTo(401);
            HttpResponse<String> login = call("POST", "/api/auth/login",
                    "{\"username\":\"" + name + "\",\"password\":\"Strong123\"}", null);
            assertThat(login.statusCode()).isEqualTo(200);
            String token = JsonPath.read(login.body(), "$.accessToken");
            assertThat(call("GET", "/api/auth/me", null, token).statusCode()).isEqualTo(200);
            assertThat(call("GET", "/api/public/matches", null, token).statusCode()).isEqualTo(200);
            assertThat(call("GET", "/api/admin/users", null, token).statusCode()).isEqualTo(403);
            assertThat(call("PATCH", "/api/admin/users/" + id + "/status", "{\"status\":\"BLOCKED\"}",
                    TestAuth.bearer(port).substring(7)).statusCode()).isEqualTo(200);
            assertThat(call("GET", "/api/auth/me", null, token).statusCode()).isEqualTo(401);
            HttpResponse<String> blockedLogin = call("POST", "/api/auth/login",
                    "{\"username\":\"" + name + "\",\"password\":\"Strong123\"}", null);
            assertThat(blockedLogin.statusCode()).isEqualTo(403);
            assertThat(JsonPath.<String>read(blockedLogin.body(), "$.detail")).isEqualTo("Account is blocked");
            assertThat(call("POST", "/api/auth/login",
                    "{\"username\":\"" + name + "\",\"password\":\"wrong-password\"}", null).statusCode())
                    .isEqualTo(401);
        } finally {
            call("DELETE", "/api/admin/users/" + id, null, TestAuth.bearer(port).substring(7));
        }
    }

    private HttpResponse<String> call(String method, String path, String body, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json");
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        builder.method(method,
                body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
