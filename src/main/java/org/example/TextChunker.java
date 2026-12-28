package org.example;

import java.util.ArrayList;
import java.util.List;

public class TextChunker {

    public List<String> splitIntoChunks(String text) {
        List<String> chunks = new ArrayList<>();

        int chunkSize = 500;
        int overlap = 100;
        int start = 0;

        while (start < text.length()) {
            int end = Math.min(start + chunkSize, text.length());

            if (end < text.length()) {
                int lastSpace = text.lastIndexOf(' ', end);

                if (lastSpace > start + chunkSize / 2) {
                    end = lastSpace;
                }
            }

            String chunk = text.substring(start, end).trim();

            if (!chunk.isEmpty()) {
                chunks.add(chunk);
            }

            start = end - overlap;

            if (start < 0) {
                start = 0;
            }

            if (end == text.length()) {
                break;
            }
        }

        return chunks;
    }
}