
package org.example;

import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {

        DocumentImporter importer = new DocumentImporter();

        /* EmbeddingService embeddingService = new EmbeddingService();
        List<Double> embedding = embeddingService.generateEmbedding("Detta är ett test.");
        System.out.println("Embedding size: " + embedding.size());*/

        Scanner scanner = new Scanner(System.in);

        System.out.println("=== NoSQL Search Engine ===");
        System.out.println("1. Import a single file");
        System.out.println("2. Import a directory");
        System.out.println("3. Search documents");
        System.out.println("4. Search document chunks");
        System.out.println("5. Show search history");

        System.out.print("Choose option: ");

        String choice = scanner.nextLine();

        if (choice.equals("1")) {
            System.out.print("Enter file path: ");
            String path = scanner.nextLine();
            importer.importFile(Path.of(path));
        } else if (choice.equals("2")) {
            System.out.print("Enter directory path: ");
            String path = scanner.nextLine();
            importer.importDirectory(Path.of(path));
        } else if (choice.equals("3")) {
            System.out.print("Enter search word: ");
            String searchText = scanner.nextLine();
            importer.search(searchText);
        } else if (choice.equals("4")) {
            System.out.print("Enter search word: ");
            String searchText = scanner.nextLine();
            importer.searchChunks(searchText);
        } else if (choice.equals("5")) {
            importer.showSearchHistory();
        } else {
            System.out.println("Invalid option");
        }

        scanner.close();
    }
}
