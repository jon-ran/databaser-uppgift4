
package org.example;

import java.util.ArrayList;
import java.util.List;

public class TextChunker {

    public List<String> splitIntoChunks(String text) {
        List<String> chunks = new ArrayList<>();

        String trimmedText = text.trim();

        if (trimmedText.isEmpty()) {
            return chunks;
        }

        String[] words = trimmedText.split("\\s+");

        int chunkSize = 300;
        int overlap = 40;
        int start = 0;

        while (start < words.length) {
            int end = Math.min(start + chunkSize, words.length);

            String chunk = String.join(
                    " ",
                    java.util.Arrays.copyOfRange(words, start, end)
            );

            chunks.add(chunk);

            if (end == words.length) {
                break;
            }

            start = end - overlap;
        }

        return chunks;
    }
}
