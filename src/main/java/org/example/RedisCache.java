package org.example;

import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;

public class RedisCache {

    private final RedisClient client;
    private final StatefulRedisConnection<String, String> connection;
    private final RedisCommands<String, String> commands;

    public RedisCache() {
        client = RedisClient.create("redis://localhost:6379");
        connection = client.connect();
        commands = connection.sync();
    }

    public String get(String key) {
        return commands.get(key);
    }

    public void set(String key, String value, long ttlSeconds) {
        commands.setex(key, ttlSeconds, value);
    }

    public long increment(String key) {
        return commands.incr(key);
    }

    public void addToHistory(String searchText) {
        commands.lpush("search_history", searchText);
        commands.ltrim("search_history", 0, 19);
    }

    public java.util.List<String> getHistory() {
        return commands.lrange("search_history", 0, -1);
    }

    public void close() {
        connection.close();
        client.shutdown();
    }
}