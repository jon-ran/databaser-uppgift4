
package org.example;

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
import java.util.HexFormat;
import java.util.stream.Stream;

public class DocumentImporter {

    private final MongoCollection<Document> collection;
    private void createTextIndex() {
        collection.createIndex(
                com.mongodb.client.model.Indexes.text("content")
        );
    }

    public DocumentImporter() {
        MongoClient client = MongoClients.create("mongodb://localhost:27017");
        collection = client.getDatabase("nosql_search").getCollection("documents");
        createTextIndex();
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

            if (existing != null && hash.equals(existing.getString("hash")) && existing.containsKey("chunks")) {
                System.out.println("Unchanged: " + path);
                return;
            }

            TextChunker chunker = new TextChunker();
            System.out.println("Generated chunks: " + chunker.splitIntoChunks(content));

            Document document = new Document()
                    .append("fileName", path.getFileName().toString())
                    .append("path", path.toAbsolutePath().normalize().toString())
                    .append("content", content)
                    .append("chunks", chunker.splitIntoChunks(content))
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
        var results = collection.find(
                com.mongodb.client.model.Filters.text(searchText)
        );

        System.out.println("\nSearch results for: " + searchText);

        for (Document document : results) {
            System.out.println("\nFile: " + document.getString("fileName"));
            System.out.println("Content: " + document.getString("content"));
        }
    }

    public void searchChunks(String searchText) {
        var results = collection.find(
                Filters.regex("chunks", searchText, "i")
        );

        System.out.println("\nChunk search results for: " + searchText);

        for (Document document : results) {
            String fileName = document.getString("fileName");
            var chunks = document.getList("chunks", String.class);

            if (chunks == null) {
                continue;
            }

            for (int i = 0; i < chunks.size(); i++) {
                String chunk = chunks.get(i);

                if (chunk.toLowerCase().contains(searchText.toLowerCase())) {
                    System.out.println("\nFile: " + fileName);
                    System.out.println("Chunk " + (i + 1) + ": " + chunk);
                }
            }
        }
    }
}
