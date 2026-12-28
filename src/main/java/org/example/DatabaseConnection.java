package org.example;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.MongoCollection;
import org.bson.Document;

import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;

public class DatabaseConnection {

    public static void main(String[] args) {

        MongoClient mongoClient = null;

        RedisClient redisClient = null;
        StatefulRedisConnection<String, String> redisConnection = null;

        try {
            System.out.println("Connecting to databases...\n");

            mongoClient = MongoClients.create(
                    "mongodb://localhost:27017"
            );

            MongoDatabase database =
                    mongoClient.getDatabase("nosql_search");

            database.runCommand(new Document("ping", 1));

            System.out.println("MongoDB connection successful!");

            MongoCollection<Document> collection =
                    database.getCollection("documents");

            System.out.println("Database: nosql_search");
            System.out.println("Collection: documents");

            redisClient = RedisClient.create(
                    "redis://localhost:6379"
            );

            redisConnection = redisClient.connect();

            RedisCommands<String, String> commands =
                    redisConnection.sync();

            String response = commands.ping();

            System.out.println("\nRedis connection successful!");
            System.out.println("Redis response: " + response);

            commands.set("test_key", "Hello Redis!");

            String value = commands.get("test_key");

            System.out.println("Redis test value: " + value);

            System.out.println("\nAll database tests successful!");

        } catch (Exception e) {

            System.out.println("Database connection failed!");
            System.out.println("Error: " + e.getMessage());

        } finally {

            if (redisConnection != null) {
                redisConnection.close();
            }

            if (redisClient != null) {
                redisClient.shutdown();
            }

            if (mongoClient != null) {
                mongoClient.close();
            }
        }
    }
}
