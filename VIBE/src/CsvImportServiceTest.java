import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

public class CsvImportServiceTest {

    private static final String HEADER =
            "event_name,category,description,venue,event_date,event_time,"
                    + "ticket_price,rows,seats_per_row\n";

    public static void main(String[] args) throws IOException {
        Path root = Files.createTempDirectory("vibe-csv-import-test-");
        int[] failures = {0};

        try {
            runTest("Valid event records and multiline fields", failures,
                    () -> testValidRecords(root));
            runTest("Malformed quoted CSV reports record number", failures,
                    () -> testMalformedCsv(root));
            runTest("Invalid CSV headers are rejected", failures,
                    () -> testInvalidHeaders(root));
            runTest("Missing mandatory fields are rejected", failures,
                    () -> testMissingFields(root));
            runTest("Duplicate events within CSV are rejected", failures,
                    () -> testDuplicateRecords(root));
            runTest("Invalid dates and times are rejected", failures,
                    () -> testInvalidDateAndTime(root));
            runTest("Negative and out-of-range prices are rejected", failures,
                    () -> testInvalidPrices(root));
            runTest("Unicode event data is preserved", failures,
                    () -> testUnicode(root));
            runTest("Invalid seat layouts are rejected", failures,
                    () -> testInvalidSeatLayouts(root));
            runTest("Invalid category and column count are rejected", failures,
                    () -> testCategoryAndColumnCount(root));

            if (failures[0] > 0) {
                throw new AssertionError(
                        failures[0] + " CSV import test(s) failed.");
            }
        } finally {
            deleteTree(root);
        }

        System.out.println("All CSV import tests passed.");
    }

    private static void testValidRecords(Path root) throws IOException {
        String csv = HEADER
                + "\"Summer, Live\",CONCERT,"
                + "\"First line \"\"quoted\"\"\nsecond line\","
                + "Auditorium,2027-06-18,19:30:00,45.50,3,12\n";
        CsvImportService.ImportEvent event = readOne(root, "valid.csv", csv);

        assertEquals("Summer, Live", event.name,
                "Comma in a quoted name was not preserved.");
        assertEquals("First line \"quoted\"\nsecond line", event.description,
                "Escaped quotes or multiline description were not preserved.");
        assertEquals(3, event.rowCount, "Row count was incorrect.");
        assertEquals(12, event.seatsPerRow,
                "Seats per row was incorrect.");
    }

    private static void testMalformedCsv(Path root) throws IOException {
        expectInvalid(root, "malformed.csv",
                HEADER + "\"Unclosed,COMEDY,desc,Hall,2027-06-18,"
                        + "19:30:00,20.00,2,10\n",
                "CSV record 2", "unterminated quoted field");
    }

    private static void testInvalidHeaders(Path root) throws IOException {
        expectInvalid(root, "headers.csv",
                "event_name,category,event_date\n", "CSV record 1",
                "invalid CSV headers");
    }

    private static void testMissingFields(Path root) throws IOException {
        expectInvalid(root, "missing.csv",
                HEADER + ",MOVIE,desc,Hall,2027-06-18,19:30:00,20.00,2,10\n",
                "CSV record 2", "event_name is required");
    }

    private static void testDuplicateRecords(Path root) throws IOException {
        String row =
                "Opening Night,MOVIE,desc,Hall,2027-06-18,19:30:00,20.00,2,10\n";
        expectInvalid(root, "duplicates.csv", HEADER + row + row,
                "CSV record 3", "duplicate event in CSV");
    }

    private static void testInvalidDateAndTime(Path root) throws IOException {
        expectInvalid(root, "date.csv",
                HEADER + "Date Test,MOVIE,desc,Hall,2027-02-29,"
                        + "19:30:00,20.00,2,10\n",
                "CSV record 2", "event_date must be a valid date");
        expectInvalid(root, "time.csv",
                HEADER + "Time Test,MOVIE,desc,Hall,2027-06-18,"
                        + "25:30:00,20.00,2,10\n",
                "CSV record 2", "event_time must be a valid time");
    }

    private static void testInvalidPrices(Path root) throws IOException {
        expectInvalid(root, "negative-price.csv",
                HEADER + "Price Test,MOVIE,desc,Hall,2027-06-18,"
                        + "19:30:00,-1.00,2,10\n",
                "CSV record 2", "ticket_price must be greater than 0");
        expectInvalid(root, "large-price.csv",
                HEADER + "Price Test,MOVIE,desc,Hall,2027-06-18,"
                        + "19:30:00,100000000.00,2,10\n",
                "CSV record 2", "ticket_price must be greater than 0");
    }

    private static void testUnicode(Path root) throws IOException {
        CsvImportService.ImportEvent event = readOne(root, "unicode.csv",
                HEADER + "Caf\u00e9 \u6771\u4eac,MOVIE,desc,Hall,"
                        + "2027-06-18,19:30:00,20.00,2,10\n");
        assertEquals("Caf\u00e9 \u6771\u4eac", event.name,
                "UTF-8 event name was not preserved.");
    }

    private static void testInvalidSeatLayouts(Path root) throws IOException {
        expectInvalid(root, "zero-rows.csv",
                HEADER + "Layout Test,MOVIE,desc,Hall,2027-06-18,"
                        + "19:30:00,20.00,0,10\n",
                "CSV record 2", "rows must be between 1 and 26");
        expectInvalid(root, "too-many-seats.csv",
                HEADER + "Layout Test,MOVIE,desc,Hall,2027-06-18,"
                        + "19:30:00,20.00,2,101\n",
                "CSV record 2", "seats_per_row must be between 1 and 100");
    }

    private static void testCategoryAndColumnCount(Path root)
            throws IOException {
        expectInvalid(root, "category.csv",
                HEADER + "Category Test,THEATRE,desc,Hall,2027-06-18,"
                        + "19:30:00,20.00,2,10\n",
                "CSV record 2", "category must be");
        expectInvalid(root, "columns.csv",
                HEADER + "Extra,MOVIE,desc,Hall,2027-06-18,"
                        + "19:30:00,20.00,2,10,extra\n",
                "CSV record 2", "expected 9 columns but found 10");
    }

    private static CsvImportService.ImportEvent readOne(
            Path root, String fileName, String csv) throws IOException {
        Path path = writeCsv(root, fileName, csv);
        GenericRecordManager<CsvImportService.ImportEvent> records =
                CsvImportService.readAndValidate(path);
        assertEquals(1, records.countRecords(),
                "Expected one validated event record.");
        return records.getRecord(0);
    }

    private static void expectInvalid(Path root, String fileName, String csv,
                                      String expectedRecord,
                                      String expectedMessage)
            throws IOException {
        Path path = writeCsv(root, fileName, csv);
        try {
            CsvImportService.readAndValidate(path);
            throw new AssertionError("Invalid CSV was accepted.");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains(expectedRecord),
                    "Error did not include record number: " + expected);
            assertTrue(expected.getMessage().contains(expectedMessage),
                    "Error did not explain the invalid data: " + expected);
        }
    }

    private static Path writeCsv(Path root, String fileName, String csv)
            throws IOException {
        Path path = root.resolve(fileName);
        FileHandlingService.writeText(path.toString(), csv);
        return path;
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

    private static void deleteTree(Path root) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(
                    java.util.Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private interface TestCase {
        void run() throws Exception;
    }
}
