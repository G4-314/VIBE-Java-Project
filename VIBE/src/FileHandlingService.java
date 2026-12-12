import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.StreamTokenizer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class FileHandlingService {

    private static final int BUFFER_SIZE = 8192;

    public static void createDirectory(String directoryPath)
            throws IOException {
        Files.createDirectories(Paths.get(directoryPath));
    }

    public static boolean fileExists(String filePath) {
        return Files.exists(Paths.get(filePath));
    }

    public static void writeText(String filePath, String text)
            throws IOException {
        Path path = Paths.get(filePath);
        createParentDirectory(path);

        try (FileWriter writer =
                     new FileWriter(filePath, StandardCharsets.UTF_8)) {
            writer.write(text);
        }
    }

    public static String readText(String filePath) throws IOException {
        StringBuilder text = new StringBuilder();
        char[] buffer = new char[BUFFER_SIZE];

        try (FileReader reader =
                     new FileReader(filePath, StandardCharsets.UTF_8)) {
            int charactersRead;
            while ((charactersRead = reader.read(buffer)) != -1) {
                text.append(buffer, 0, charactersRead);
            }
        }

        return text.toString();
    }

    public static String tokenizeTicketSummary(String filePath)
            throws IOException {
        StringBuilder tokens = new StringBuilder();

        try (FileReader reader =
                     new FileReader(filePath, StandardCharsets.UTF_8)) {
            StreamTokenizer tokenizer = new StreamTokenizer(reader);
            int tokenType;

            while ((tokenType = tokenizer.nextToken())
                    != StreamTokenizer.TT_EOF) {
                if (tokens.length() > 0) {
                    tokens.append(System.lineSeparator());
                }

                if (tokenType == StreamTokenizer.TT_WORD) {
                    tokens.append("WORD: ").append(tokenizer.sval);
                } else if (tokenType == StreamTokenizer.TT_NUMBER) {
                    tokens.append("NUMBER: ").append(tokenizer.nval);
                } else if (tokenType == '"') {
                    tokens.append("QUOTED: ").append(tokenizer.sval);
                } else {
                    tokens.append("SYMBOL: ").append((char) tokenType);
                }
            }
        }

        return tokens.toString();
    }

    public static void appendText(String filePath, String text)
            throws IOException {
        Path path = Paths.get(filePath);
        createParentDirectory(path);

        try (FileWriter writer =
                     new FileWriter(filePath, StandardCharsets.UTF_8, true)) {
            writer.write(text);
        }
    }

    public static void copyFile(String sourcePath, String destinationPath)
            throws IOException {
        Path source = Paths.get(sourcePath).toAbsolutePath().normalize();
        Path destination =
                Paths.get(destinationPath).toAbsolutePath().normalize();

        if (source.equals(destination)) {
            throw new IOException(
                    "Source and destination must be different files.");
        }

        createParentDirectory(destination);

        try (FileInputStream input =
                     new FileInputStream(source.toFile());
             FileOutputStream output =
                     new FileOutputStream(destination.toFile())) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int bytesRead;

            while ((bytesRead = input.read(buffer)) != -1) {
                output.write(buffer, 0, bytesRead);
            }
        }
    }

    private static void createParentDirectory(Path path)
            throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
    }
}
