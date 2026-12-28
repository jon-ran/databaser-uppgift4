
package org.example;

import java.nio.file.Path;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {

        DocumentImporter importer = new DocumentImporter();

        Scanner scanner = new Scanner(System.in);

        System.out.println("=== NoSQL Search Engine ===");
        System.out.println("1. Import a single file");
        System.out.println("2. Import a directory");

        System.out.print("Choose option: ");

        String choice = scanner.nextLine();

        System.out.print("Enter file or directory path: ");

        String path = scanner.nextLine();

        if (choice.equals("1")) {
            importer.importFile(Path.of(path));

        } else if (choice.equals("2")) {
            importer.importDirectory(Path.of(path));

        } else {
            System.out.println("Invalid option");
        }

        scanner.close();
    }
}
