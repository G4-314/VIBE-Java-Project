import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.Stream;

public class FileHandlingServiceTest {

    public static void main(String[] args) throws IOException {
        Path root = Files.createTempDirectory("vibe-file-service-test-");
        int[] failures = {0};

        try {
            runTest("Existing file-handling functions", failures,
                    () -> testExistingFunctions(root));
            runTest("StreamTokenizer word and number tokens", failures,
                    () -> testTicketSummaryTokens(root));
            runTest("Empty file read and copy", failures,
                    () -> testEmptyFiles(root));
            runTest("Missing source file reports IOException", failures,
                    () -> testMissingSource(root));
            runTest("Invalid paths report errors", failures,
                    () -> testInvalidPaths(root));
            runTest("Copy larger than the buffer", failures,
                    () -> testLargeFileCopy(root));
            runTest("File resources close after use", failures,
                    () -> testResourceClosure(root));
        } finally {
            deleteTree(root);
        }

        if (failures[0] > 0) {
            throw new AssertionError(failures[0] + " file-handling test(s) failed.");
        }

        System.out.println("All file-handling tests passed.");
    }

    private static void testExistingFunctions(Path root) throws IOException {
        Path directory = root.resolve("manual/deep");
        Path textFile = root.resolve("automatic/text/sample.txt");
        Path sourceFile = root.resolve("source.bin");
        Path copiedFile = root.resolve("copy/deep/copied.bin");

        FileHandlingService.createDirectory(directory.toString());
        assertTrue(Files.isDirectory(directory), "Directory was not created.");
        assertTrue(!FileHandlingService.fileExists(textFile.toString()),
                "Nonexistent file was reported as existing.");

        FileHandlingService.writeText(textFile.toString(), "alpha\u03A9");
        assertTrue(FileHandlingService.fileExists(textFile.toString()),
                "Created file was not found.");
        FileHandlingService.appendText(textFile.toString(), "+beta");
        assertEquals("alpha\u03A9+beta",
                FileHandlingService.readText(textFile.toString()),
                "Text write, read, or append failed.");

        byte[] expectedBytes =
                new byte[] {0, 1, 127, (byte) 128, (byte) 255};
        Files.write(sourceFile, expectedBytes);
        FileHandlingService.copyFile(
                sourceFile.toString(), copiedFile.toString());
        assertTrue(Arrays.equals(
                        expectedBytes, Files.readAllBytes(copiedFile)),
                "Copied file contents differ from the source.");

        boolean sameFileRejected = false;
        try {
            FileHandlingService.copyFile(
                    copiedFile.toString(), copiedFile.toString());
        } catch (IOException expected) {
            sameFileRejected = true;
        }
        assertTrue(sameFileRejected, "Copying a file onto itself was allowed.");
        assertTrue(Arrays.equals(
                        expectedBytes, Files.readAllBytes(copiedFile)),
                "Same-file copy changed the destination.");
    }

    private static void testTicketSummaryTokens(Path root) throws IOException {
        Path summary = root.resolve("ticket-summary.txt");
        FileHandlingService.writeText(summary.toString(),
                "BookingReference \"VIBE-101\"\n"
                        + "SeatCount 3\n"
                        + "TotalAmount 1500.50\n");

        String tokens =
                FileHandlingService.tokenizeTicketSummary(summary.toString());
        String expected = String.join(System.lineSeparator(),
                "WORD: BookingReference",
                "QUOTED: VIBE-101",
                "WORD: SeatCount",
                "NUMBER: 3.0",
                "WORD: TotalAmount",
                "NUMBER: 1500.5");
        assertEquals(expected, tokens,
                "Ticket summary token types or values were incorrect.");
    }

    private static void testEmptyFiles(Path root) throws IOException {
        Path emptyFile = root.resolve("empty.txt");
        Path copiedEmptyFile = root.resolve("empty-copy/empty.txt");
        Files.createFile(emptyFile);

        assertEquals("", FileHandlingService.readText(emptyFile.toString()),
                "Reading an empty file should return empty text.");
        FileHandlingService.copyFile(
                emptyFile.toString(), copiedEmptyFile.toString());
        assertEquals(0L, Files.size(copiedEmptyFile),
                "Copying an empty file should create an empty destination.");
    }

    private static void testMissingSource(Path root) throws IOException {
        Path missingFile = root.resolve("missing/source.txt");
        Path destination = root.resolve("missing-copy/copy.txt");

        boolean ioExceptionThrown = false;
        try {
            FileHandlingService.copyFile(
                    missingFile.toString(), destination.toString());
        } catch (IOException expected) {
            ioExceptionThrown = true;
        }
        assertTrue(ioExceptionThrown,
                "Copying a missing source should throw IOException.");
        assertTrue(!Files.exists(destination),
                "A destination was created for a missing source.");
    }

    private static void testInvalidPaths(Path root) throws IOException {
        Path parentFile = root.resolve("not-a-directory");
        Files.write(parentFile, new byte[] {1});
        Path invalidChild = parentFile.resolve("child.txt");

        boolean ioExceptionThrown = false;
        try {
            FileHandlingService.writeText(invalidChild.toString(), "text");
        } catch (IOException expected) {
            ioExceptionThrown = true;
        }
        assertTrue(ioExceptionThrown,
                "Writing beneath a regular file should throw IOException.");

        boolean invalidPathThrown = false;
        try {
            FileHandlingService.fileExists("invalid\u0000path");
        } catch (InvalidPathException expected) {
            invalidPathThrown = true;
        }
        assertTrue(invalidPathThrown,
                "A malformed path should not be silently accepted.");
    }

    private static void testLargeFileCopy(Path root) throws IOException {
        byte[] expectedBytes = new byte[8192 * 3 + 257];
        for (int i = 0; i < expectedBytes.length; i++) {
            expectedBytes[i] = (byte) (i * 31);
        }

        Path sourceFile = root.resolve("large/source.bin");
        Path copiedFile = root.resolve("large-copy/copied.bin");
        Files.createDirectories(sourceFile.getParent());
        Files.write(sourceFile, expectedBytes);
        FileHandlingService.copyFile(
                sourceFile.toString(), copiedFile.toString());

        assertTrue(Arrays.equals(
                        expectedBytes, Files.readAllBytes(copiedFile)),
                "Large copied file contents differ from the source.");
    }

    private static void testResourceClosure(Path root) throws IOException {
        Path textFile = root.resolve("resource/text.txt");
        FileHandlingService.writeText(textFile.toString(), "closed writer");
        assertEquals("closed writer",
                FileHandlingService.readText(textFile.toString()),
                "Text reader did not read expected contents.");
        assertEquals(String.join(System.lineSeparator(),
                        "WORD: closed", "WORD: writer"),
                FileHandlingService.tokenizeTicketSummary(textFile.toString()),
                "Tokenizer did not read expected contents.");
        Files.delete(textFile);

        Path sourceFile = root.resolve("resource/source.bin");
        Path copiedFile = root.resolve("resource-copy/copied.bin");
        Files.write(sourceFile, new byte[] {4, 5, 6});
        FileHandlingService.copyFile(
                sourceFile.toString(), copiedFile.toString());
        assertTrue(Arrays.equals(new byte[] {4, 5, 6},
                        Files.readAllBytes(copiedFile)),
                "Copied bytes were not available after the copy returned.");
        Files.delete(sourceFile);
        Files.delete(copiedFile);
    }

    private static void runTest(String name, int[] failures, TestCase test) {
        try {
            test.run();
            System.out.println("PASS: " + name);
        } catch (Exception | AssertionError failure) {
            failures[0]++;
            System.out.println("FAIL: " + name + " - " + failure);
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertEquals(
            Object expected, Object actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(
                    message + " Expected: " + expected + ", actual: " + actual);
        }
    }

    private static void deleteTree(Path root) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private interface TestCase {
        void run() throws Exception;
    }
}
