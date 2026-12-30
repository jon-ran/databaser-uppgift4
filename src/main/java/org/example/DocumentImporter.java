
package org.example;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import org.bson.Document;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import java.util.Comparator;

public class DocumentImporter {

    private final MongoCollection<Document> collection;
    private final RedisCache cache;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final EmbeddingService embeddingService = new EmbeddingService();
    private final MongoClient client;
    private void createTextIndex() {
        collection.createIndex(
                com.mongodb.client.model.Indexes.text("content")
        );
    }

    public DocumentImporter() {
        client = MongoClients.create("mongodb://localhost:27017");
        collection = client.getDatabase("nosql_search").getCollection("documents");
        createTextIndex();
        cache = new RedisCache();
    }

    public void importFile(Path path) {

        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            System.out.println("Invalid file: " + path);
            return;
        }

        String fileName = path.getFileName().toString().toLowerCase();

        if (!fileName.endsWith(".txt") && !fileName.endsWith(".md")) {
            System.out.println("Unsupported file format: " + path);
            return;
        }

        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);

            if (content.isBlank()) {
                System.out.println("Empty file: " + path);
                return;
            }

            String hash = calculateHash(content);

            Document existing = collection
                    .find(Filters.eq("path", path.toAbsolutePath().normalize().toString()))
                    .first();

            if (existing != null && hash.equals(existing.getString("hash")) && hasEmbeddings(existing)) {
                System.out.println("Unchanged: " + path);
                return;
            }

            TextChunker chunker = new TextChunker();
            System.out.println("Generated chunks: " + chunker.splitIntoChunks(content));

            Document document = new Document()
                    .append("fileName", path.getFileName().toString())
                    .append("path", path.toAbsolutePath().normalize().toString())
                    .append("content", content)
                    .append("chunks", createChunkDocuments(content))
                    .append("hash", hash)
                    .append("lastModified", Instant.now().toString());

            collection.replaceOne(
                    Filters.eq("path", path.toAbsolutePath().normalize().toString()),
                    document,
                    new com.mongodb.client.model.ReplaceOptions().upsert(true)
            );

            System.out.println("Saved document with chunks: " + document.get("chunks"));

            System.out.println("Imported: " + path);

        } catch (IOException e) {
            System.out.println("Could not read file: " + path);
            System.out.println(e.getMessage());
        }
    }

    public void importDirectory(Path directory) {

        if (!Files.exists(directory) || !Files.isDirectory(directory)) {
            System.out.println("Invalid directory: " + directory);
            return;
        }

        try (Stream<Path> files = Files.walk(directory)) {
            files.filter(Files::isRegularFile)
                    .forEach(this::importFile);

        } catch (IOException e) {
            System.out.println("Could not read directory: " + directory);
            System.out.println(e.getMessage());
        }
    }

    private String calculateHash(String content) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);

        } catch (Exception e) {
            throw new RuntimeException("Could not calculate hash", e);
        }
    }


    public void search(String searchText) {
        long searchCount = cache.increment("search_count");
        cache.addToHistory(searchText);

        String cacheKey = createCacheKey(searchText);
        String cachedResult = cache.get(cacheKey);
        if (cachedResult != null) {
            cache.increment("cache_hits");
            System.out.println("\nCache hit! Results retrieved from Redis.");
            System.out.println(cachedResult);
            return;
        }

        cache.increment("cache_misses");
        System.out.println("\nCache miss! Searching MongoDB.");

        var results = collection.find(
                Filters.text(searchText)
        ).projection(
                com.mongodb.client.model.Projections.metaTextScore("score")
        ).sort(
                com.mongodb.client.model.Sorts.metaTextScore("score")
        );

        StringBuilder output = new StringBuilder();
        output.append("Search results for: ").append(searchText).append("\n");

        boolean found = false;

        for (Document document : results) {
            found = true;

            String content = document.getString("content");
            String fileName = document.getString("fileName");
            Double score = document.getDouble("score");

            int matchPosition = content.toLowerCase()
                    .indexOf(searchText.toLowerCase());

            String excerpt;

            if (matchPosition >= 0) {
                int start = Math.max(0, matchPosition - 60);
                int end = Math.min(content.length(), matchPosition + searchText.length() + 100);
                excerpt = content.substring(start, end);
            } else {
                excerpt = content.substring(0, Math.min(content.length(), 160));
            }

            output.append("\nFile: ").append(fileName);
            output.append("\nExcerpt: ").append(excerpt);
            output.append("\nMatch score: ").append(score);
            output.append("\n");
        }

        if (!found) {
            output.append("\nNo results found.");
        }

        String result = output.toString();

        cache.set(cacheKey, result, 300);

        System.out.println(result);
    }




    public void searchChunks(String searchText) {

        cache.increment("search_count");
        cache.addToHistory(searchText);

        String cacheKey = "vector_search:" + searchText.toLowerCase().trim();
        String cachedResult = cache.get(cacheKey);

        if (cachedResult != null) {
            cache.increment("cache_hits");
            System.out.println(cachedResult);
            return;
        }

        cache.increment("cache_misses");

        List<Double> searchEmbedding =
                embeddingService.generateEmbedding(searchText);

        List<Document> results = collection.find().into(new ArrayList<>());

        List<Document> matches = new ArrayList<>();

        for (Document document : results) {

            String fileName = document.getString("fileName");
            List<?> chunks = document.getList("chunks", Object.class);

            if (chunks == null) {
                continue;
            }

            for (int i = 0; i < chunks.size(); i++) {

                if (!(chunks.get(i) instanceof Document chunk)) {
                    continue;
                }

                String chunkText = chunk.getString("text");
                List<Double> chunkEmbedding =
                        chunk.getList("embedding", Double.class);

                if (chunkText == null || chunkEmbedding == null) {
                    continue;
                }

                double similarity = embeddingService.cosineSimilarity(
                        searchEmbedding,
                        chunkEmbedding
                );

                if (similarity >= 0.5) {

                    Document match = new Document()
                            .append("fileName", fileName)
                            .append("chunkNumber", i + 1)
                            .append("text", chunkText)
                            .append("similarity", similarity);

                    matches.add(match);
                }
            }
        }

        matches.sort(
                Comparator.comparingDouble(
                        (Document match) -> match.getDouble("similarity")
                ).reversed()
        );

        StringBuilder output = new StringBuilder();

        output.append("\nSemantic search results for: ")
                .append(searchText);

        if (matches.isEmpty()) {

            output.append("\nNo relevant chunks found.");

        } else {

            int limit = Math.min(matches.size(), 5);

            for (int i = 0; i < limit; i++) {

                Document match = matches.get(i);

                output.append("\n\nRank: ").append(i + 1);
                output.append("\nFile: ").append(match.getString("fileName"));
                output.append("\nChunk: ").append(match.getInteger("chunkNumber"));
                output.append("\nText: ").append(match.getString("text"));
                output.append("\nSimilarity: ").append(match.getDouble("similarity"));
            }
        }

        String result = output.toString();

        cache.set(cacheKey, result, 300);

        System.out.println(result);
    }



    private String createCacheKey(String searchText) {
        return "search:" + searchText.toLowerCase().trim();
    }

    public void showSearchHistory() {
        var history = cache.getHistory();

        System.out.println("\nSearch history:");

        if (history.isEmpty()) {
            System.out.println("No searches found.");
            return;
        }

        for (String search : history) {
            System.out.println(search);
        }
    }

    private List<Document> createChunkDocuments(String content) {
        TextChunker chunker = new TextChunker();
        List<String> chunks = chunker.splitIntoChunks(content);
        List<Document> chunkDocuments = new ArrayList<>();

        for (String chunk : chunks) {
            List<Double> embedding = embeddingService.generateEmbedding(chunk);

            Document chunkDocument = new Document()
                    .append("text", chunk)
                    .append("embedding", embedding);

            chunkDocuments.add(chunkDocument);
        }

        return chunkDocuments;
    }

    private boolean hasEmbeddings(Document document) {
        List<?> chunks = document.getList("chunks", Object.class);

        if (chunks == null || chunks.isEmpty()) {
            return false;
        }

        for (Object item : chunks) {
            if (!(item instanceof Document chunk) || !chunk.containsKey("embedding")) {
                return false;
            }
        }

        return true;
    }
    
    public void close() {
        cache.close();
        client.close();
    }
}
