package com.xt.travelagent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TravelPreviewIntegrationTests {

    private static final String PLAN = """
            {"departure":"2028-02-28","returnDate":"2028-03-01","travelers":2,"rooms":1,
             "budgetCny":2000,"transportPerPersonCny":200.50,"roomPerNightCny":400,
             "dailyPerPersonCny":99.99,"action":"PREVIEW"}
            """;
    private final JsonMapper json = new JsonMapper();
    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort int port;
    @Autowired TravelPreviewTool tool;

    private HttpResponse<String> post(String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/travel/preview"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void servesLocalCalculator() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/"))
                .timeout(Duration.ofSeconds(10)).GET().build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("旅行预算试算", "/api/travel/preview", "PREVIEW");
    }

    @Test
    void httpAndSpringAiCallbackShareOneReadOnlyPolicy() throws Exception {
        var tools = ToolCallbacks.from(tool);
        assertThat(tools).hasSize(1);
        assertThat(tools[0].getToolDefinition().name()).isEqualTo("previewTravelBudget");
        assertThat(tools[0].getToolMetadata().returnDirect()).isTrue();
        for (String action : new String[] {"PREVIEW", "PAY"}) {
            var body = PLAN.replace("PREVIEW", action);
            var response = post(body);
            assertThat(response.statusCode()).isEqualTo(200);
            var http = json.readTree(response.body());
            var callback = json.readTree(tools[0].call("{\"plan\":" + body + "}"));
            assertThat(http).isEqualTo(callback);
            assertThat(http.get("executionAllowed").booleanValue()).isFalse();
            assertThat(http.get("decision").asString()).isEqualTo(
                    action.equals("PREVIEW") ? "WITHIN_BUDGET" : "ACTION_DENIED");
        }
    }

    @Test
    void returnsClientErrorForMalformedOrInvalidRequests() throws Exception {
        for (String invalid : new String[] {
                "{", "{}", PLAN.replace("PREVIEW", "UNKNOWN"),
                PLAN.replace("\"PREVIEW\"", "0"), PLAN.replace("\"travelers\":2", "\"travelers\":2.5"),
                PLAN.replace("99.99", "12.345"), PLAN.replace("2028-03-01", "2028-02-27"),
                PLAN.replace("}", ",\"approved\":true}")}) {
            var response = post(invalid);
            assertThat(response.statusCode()).as(invalid).isEqualTo(400);
            assertThat(json.readTree(response.body()).has("detail")).isTrue();
        }
    }
}
