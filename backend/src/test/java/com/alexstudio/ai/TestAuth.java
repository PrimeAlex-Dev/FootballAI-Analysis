package com.alexstudio.ai;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import com.jayway.jsonpath.JsonPath;

final class TestAuth {
    private static final ConcurrentHashMap<Integer, String> TOKENS = new ConcurrentHashMap<>();

    private TestAuth() {
    }

    static String bearer(int port) {
        return "Bearer " + TOKENS.computeIfAbsent(port, TestAuth::login);
    }

    private static String login(int port) {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/login"))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"test_admin\",\"password\":\"Admin123\"}"))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Test admin login failed: " + response.statusCode());
            }
            return JsonPath.read(response.body(), "$.accessToken");
        } catch (Exception exception) {
            throw new IllegalStateException("Test admin login failed", exception);
        }
    }
}
