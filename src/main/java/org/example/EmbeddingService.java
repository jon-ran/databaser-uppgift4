package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

public class EmbeddingService {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public EmbeddingService() {
        httpClient = HttpClient.newHttpClient();
        objectMapper = new ObjectMapper();
    }

    public List<Double> generateEmbedding(String text) {
        try {
            String json = objectMapper.writeValueAsString(
                    new EmbeddingRequest("nomic-embed-text", text)
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("http://localhost:11434/api/embeddings"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode embedding = root.get("embedding");

            List<Double> vector = new ArrayList<>();

            for (JsonNode value : embedding) {
                vector.add(value.asDouble());
            }

            return vector;

        } catch (Exception e) {
            throw new RuntimeException("Could not generate embedding", e);
        }
    }

    private record EmbeddingRequest(String model, String prompt) {
    }
}