import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

public class CsvExportServiceTest {

    public static void main(String[] args) throws IOException {
        Path root = Files.createTempDirectory("vibe-csv-export-test-");
        int[] failures = {0};

        try {
            runTest("CSV commas, quotes, and multiline values", failures,
                    CsvExportServiceTest::testEscaping);
            runTest("UTF-8, null values, and formula injection", failures,
                    CsvExportServiceTest::testUnicodeNullAndFormulaSafety);
            runTest("Nested output directory and UTF-8 file writing", failures,
                    () -> testFileWriting(root));
            runTest("Empty records produce headers only", failures,
                    () -> testEmptyRecords(root));
            runTest("Booking seat aggregation beyond SQL concat limits",
                    failures, CsvExportServiceTest::testLargeBookingSeats);
            runTest("Populated booking export includes booking ID 11",
                    failures, () -> testPopulatedBookingExport(root));
            runTest("Invalid output paths report IOException", failures,
                    () -> testInvalidPath(root));
        } finally {
            deleteTree(root);
        }

        if (failures[0] > 0) {
            throw new AssertionError(
                    failures[0] + " CSV export test(s) failed.");
        }

        System.out.println("All CSV export tests passed.");
    }

    private static void testEscaping() {
        String row = CsvExportService.formatCsvRow(Arrays.asList(
                "plain", "comma,value", "say \"hello\"", "first line\nsecond"));

        assertEquals("\"plain\",\"comma,value\",\"say \"\"hello\"\"\","
                        + "\"first line\nsecond\"",
                row, "CSV fields were not escaped correctly.");
    }

    private static void testUnicodeNullAndFormulaSafety() {
        String row = CsvExportService.formatCsvRow(Arrays.asList(
                "caf\u00e9 \u6771\u4eac", null, "=1+1", " \t@SUM(A1:A2)",
                "+cmd", "-2"));

        assertEquals("\"caf\u00e9 \u6771\u4eac\",\"\",\"'=1+1\","
                        + "\"' \t@SUM(A1:A2)\",\"'+cmd\",\"'-2\"",
                row, "Unicode, null, or spreadsheet formula data was mishandled.");
    }

    private static void testFileWriting(Path root) throws IOException {
        Path output = root.resolve("nested/exports/events.csv");
        List<String> rows = Collections.singletonList(
                CsvExportService.formatCsvRow(
                        Arrays.asList("7", "Caf\u00e9 \u6771\u4eac")));

        CsvExportService.writeCsv(output, Arrays.asList("id", "name"), rows);

        assertTrue(Files.isRegularFile(output),
                "The nested output directory or CSV file was not created.");
        assertEquals("\"id\",\"name\"" + System.lineSeparator()
                        + "\"7\",\"Caf\u00e9 \u6771\u4eac\""
                        + System.lineSeparator(),
                FileHandlingService.readText(output.toString()),
                "CSV file contents or UTF-8 encoding were incorrect.");
    }

    private static void testEmptyRecords(Path root) throws IOException {
        Path output = root.resolve("empty.csv");
        CsvExportService.writeCsv(output, Arrays.asList("id", "name"),
                Collections.emptyList());

        assertEquals("\"id\",\"name\"" + System.lineSeparator(),
                FileHandlingService.readText(output.toString()),
                "An empty export should contain only its CSV header.");
    }

    private static void testLargeBookingSeats() {
        CsvExportService.BookingCsvRow booking =
                new CsvExportService.BookingCsvRow(
                        1, "VIBE-LARGE", "8", "395.00", "PENDING");
        for (int seat = 1; seat <= 395; seat++) {
            booking.addSeat("A" + seat);
        }

        List<String> fields = booking.toFields();
        assertEquals(395, 1 + countOccurrences(fields.get(2), ";"),
                "Seat aggregation did not retain every seat.");
        assertEquals("VIBE-LARGE", fields.get(0),
                "Seats should remain in one booking record.");
    }

    private static void testPopulatedBookingExport(Path root)
            throws IOException {
        CsvExportService.BookingCsvRow booking =
                new CsvExportService.BookingCsvRow(
                        11, "VIBE-LOCAL-11", "42", "225.50", "CONFIRMED");
        booking.addSeat("A1");
        booking.addSeat("A2");
        Path output = root.resolve("populated-bookings.csv");

        CsvExportService.writeCsv(output,
                Arrays.asList("booking_reference", "event_id", "booked_seats",
                        "total_amount", "booking_status"),
                Collections.singletonList(CsvExportService.formatCsvRow(
                        booking.toFields())));

        assertEquals(11, booking.bookingId,
                "The local booking fixture did not use booking ID 11.");
        assertEquals("\"booking_reference\",\"event_id\",\"booked_seats\","
                        + "\"total_amount\",\"booking_status\""
                        + System.lineSeparator()
                        + "\"VIBE-LOCAL-11\",\"42\",\"A1;A2\","
                        + "\"225.50\",\"CONFIRMED\""
                        + System.lineSeparator(),
                FileHandlingService.readText(output.toString()),
                "Populated booking data was not exported correctly.");
    }

    private static void testInvalidPath(Path root) throws IOException {
        Path regularFile = root.resolve("not-a-directory");
        Files.write(regularFile, new byte[] {1});
        Path invalidOutput = regularFile.resolve("events.csv");

        boolean ioExceptionThrown = false;
        try {
            CsvExportService.writeCsv(invalidOutput,
                    Collections.singletonList("id"),
                    Collections.emptyList());
        } catch (IOException expected) {
            ioExceptionThrown = true;
        }

        assertTrue(ioExceptionThrown,
                "Writing beneath a regular file should throw IOException.");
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

    private static void assertEquals(Object expected, Object actual,
                                     String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(
                    message + " Expected: " + expected + ", actual: " + actual);
        }
    }

    private static int countOccurrences(String text, String value) {
        int count = 0;
        int offset = 0;
        while ((offset = text.indexOf(value, offset)) >= 0) {
            count++;
            offset += value.length();
        }
        return count;
    }

    private static void deleteTree(Path root) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(java.util.Comparator.reverseOrder())
                    .toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private interface TestCase {
        void run() throws Exception;
    }
}
