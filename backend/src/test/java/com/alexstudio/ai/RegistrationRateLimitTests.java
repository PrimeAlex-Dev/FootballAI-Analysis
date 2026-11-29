package com.alexstudio.ai;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
@ActiveProfiles("test")
class RegistrationRateLimitTests {
    @LocalServerPort
    private int port;

    @Test
    void invalidRequestsCountAndOnlyRegistrationIsLimited() throws Exception {
        String ip = "192.0.2.41";
        for (int attempt = 0; attempt < 40; attempt++) {
            assertThat(call("/api/auth/register", "{}", ip).statusCode()).isEqualTo(400);
        }
        HttpResponse<String> limited = call("/api/auth/register", "{}", ip);
        assertThat(limited.statusCode()).isEqualTo(429);
        assertThat(limited.headers().firstValue("Retry-After")).isPresent();
        assertThat(call("/api/auth/login", "{}", ip).statusCode()).isEqualTo(400);
        assertThat(call("/api/auth/register", "{}", "192.0.2.42").statusCode()).isEqualTo(400);
    }

    @Test
    void onlySuccessfulRegistrationsReachTheFiveAccountLimit() throws Exception {
        String ip = "192.0.2.43";
        String prefix = "limit" + UUID.randomUUID().toString().replace("-", "");
        String first = body(prefix + "a");
        assertThat(call("/api/auth/register", first, ip).statusCode()).isEqualTo(201);
        assertThat(call("/api/auth/register", first, ip).statusCode()).isEqualTo(409);
        for (int index = 1; index < 5; index++) {
            assertThat(call("/api/auth/register", body(prefix + index), ip).statusCode()).isEqualTo(201);
        }
        assertThat(call("/api/auth/register", body(prefix + "extra"), ip).statusCode()).isEqualTo(429);
    }

    private String body(String username) {
        return "{\"username\":\"" + username + "\",\"password\":\"Pass123\"}";
    }

    private HttpResponse<String> call(String path, String body, String ip) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json").header("X-Real-IP", ip)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
