import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

public class TicketGenerationServiceTest {

    public static void main(String[] args) throws IOException {
        Path root = Files.createTempDirectory("vibe-ticket-test-");
        int[] failures = {0};

        try {
            runTest("Ticket includes booking, event, and all seats", failures,
                    TicketGenerationServiceTest::testTicketFormatting);
            runTest("Unicode ticket text is preserved", failures,
                    TicketGenerationServiceTest::testUnicode);
            runTest("Safe filenames reject traversal and invalid names",
                    failures, () -> testFilenameSafety(root));
            runTest("Ticket directory is created", failures,
                    () -> testDirectoryCreation(root));
            runTest("Regeneration overwrites the same ticket", failures,
                    () -> testRegeneration(root));
            runTest("Invalid output paths report IOException", failures,
                    () -> testInvalidPath(root));
            runTest("Only confirmed bookings may receive tickets", failures,
                    TicketGenerationServiceTest::testBookingStatuses);

            if (failures[0] > 0) {
                throw new AssertionError(
                        failures[0] + " ticket generation test(s) failed.");
            }
        } finally {
            deleteTree(root);
        }

        System.out.println("All ticket generation tests passed.");
    }

    private static void testTicketFormatting() throws IOException {
        TicketGenerationService.TicketDetails ticket = ticket();
        ticket.seats.addRecord(new TicketGenerationService.TicketSeat(
                "A1", new BigDecimal("100.00")));
        ticket.seats.addRecord(new TicketGenerationService.TicketSeat(
                "A2", new BigDecimal("125.50")));

        String text = TicketGenerationService.formatTicket(ticket);

        assertContains(text, "Booking Reference: VIBE-ABC123",
                "Booking reference was missing.");
        assertContains(text, "Customer Name: Asha Kumar",
                "Customer name was missing.");
        assertContains(text, "Event: Live Music",
                "Event name was missing.");
        assertContains(text, "Category: CONCERT",
                "Event category was missing.");
        assertContains(text, "Venue: Main Auditorium",
                "Venue was missing.");
        assertContains(text, "Date: 2027-06-18",
                "Event date was missing.");
        assertContains(text, "Time: 19:30:00",
                "Event time was missing.");
        assertContains(text, "Booking Status: CONFIRMED",
                "Booking status was missing.");
        assertContains(text, "A1 - Ticket Price: Rs. 100.00",
                "First historical seat price was missing.");
        assertContains(text, "A2 - Ticket Price: Rs. 125.50",
                "Second historical seat price was missing.");
        assertContains(text, "Total Amount: Rs. 225.50",
                "Booking total was missing.");
        assertEquals(1, countOccurrences(text, "Booking Reference:"),
                "Multiple seats should produce one ticket per booking.");
    }

    private static void testUnicode() throws IOException {
        TicketGenerationService.TicketDetails ticket =
                new TicketGenerationService.TicketDetails(
                        "VIBE-ABC123", "Asha Kumar",
                        "Caf\u00e9 \u6771\u4eac", "CONCERT",
                        "Main Auditorium", "2027-06-18", "19:30:00",
                        new BigDecimal("50.00"), "CONFIRMED");
        ticket.seats.addRecord(new TicketGenerationService.TicketSeat(
                "B3", new BigDecimal("50.00")));
        String text = TicketGenerationService.formatTicket(ticket);

        assertContains(text, "Event: Caf\u00e9 \u6771\u4eac",
                "Unicode event text was not preserved.");
    }

    private static void testFilenameSafety(Path root) throws IOException {
        Path ticketPath = TicketGenerationService.ticketPath(
                root.resolve("tickets"), "VIBE-ABC_123");
        assertEquals("VIBE-ABC_123.txt",
                ticketPath.getFileName().toString(),
                "Safe booking reference was not used as the filename.");

        expectUnsafeReference(root, "../outside");
        expectUnsafeReference(root, "VIBE/ABC");
        expectUnsafeReference(root, "CON");
        expectUnsafeReference(root, "bad reference");
    }

    private static void testDirectoryCreation(Path root) throws IOException {
        Path output = TicketGenerationService.ticketPath(
                root.resolve("new/nested/tickets"), "VIBE-DIR1");
        TicketGenerationService.writeTicket(output, "ticket");

        assertTrue(Files.isRegularFile(output),
                "Ticket file or parent directories were not created.");
        assertEquals("ticket",
                FileHandlingService.readText(output.toString()),
                "Written ticket contents were incorrect.");
    }

    private static void testRegeneration(Path root) throws IOException {
        Path directory = root.resolve("regenerated-tickets");
        Path output = TicketGenerationService.ticketPath(
                directory, "VIBE-REGEN");

        TicketGenerationService.writeTicket(output, "old ticket");
        TicketGenerationService.writeTicket(output, "new ticket");

        assertEquals("new ticket",
                FileHandlingService.readText(output.toString()),
                "Ticket regeneration did not replace the previous contents.");
        try (Stream<Path> files = Files.list(directory)) {
            assertEquals(1L, files.count(),
                    "Regeneration should not create a duplicate ticket file.");
        }
    }

    private static void testInvalidPath(Path root) throws IOException {
        Path regularFile = root.resolve("not-a-directory");
        Files.write(regularFile, new byte[] {1});
        Path output = regularFile.resolve("VIBE-INVALID.txt");

        boolean ioExceptionThrown = false;
        try {
            TicketGenerationService.writeTicket(output, "ticket");
        } catch (IOException expected) {
            ioExceptionThrown = true;
        }
        assertTrue(ioExceptionThrown,
                "Writing beneath a regular file should throw IOException.");
    }

    private static void testBookingStatuses() throws IOException {
        TicketGenerationService.validateBookingStatus("CONFIRMED");
        expectInvalidStatus("PENDING", "pending");
        expectInvalidStatus("CANCELLED", "cancelled");
        expectInvalidStatus("UNKNOWN", "not confirmed");

        try {
            TicketGenerationService.requireTicketFound(null);
            throw new AssertionError("A nonexistent booking was accepted.");
        } catch (IOException expected) {
            assertContains(expected.getMessage(), "not found",
                    "Missing-booking error was unclear.");
        }
    }

    private static void expectInvalidStatus(String status, String message)
            throws IOException {
        try {
            TicketGenerationService.validateBookingStatus(status);
            throw new AssertionError(
                    "Non-confirmed booking status was accepted: " + status);
        } catch (IOException expected) {
            assertContains(expected.getMessage(), message,
                    "Status error message was unclear.");
        }
    }

    private static void expectUnsafeReference(Path root, String reference)
            throws IOException {
        try {
            TicketGenerationService.ticketPath(root, reference);
            throw new AssertionError(
                    "Unsafe booking reference was accepted: " + reference);
        } catch (IOException expected) {
            assertContains(expected.getMessage(), "not safe",
                    "Unsafe reference error was unclear.");
        }
    }

    private static TicketGenerationService.TicketDetails ticket() {
        return new TicketGenerationService.TicketDetails(
                "VIBE-ABC123", "Asha Kumar", "Live Music", "CONCERT",
                "Main Auditorium", "2027-06-18", "19:30:00",
                new BigDecimal("225.50"), "CONFIRMED");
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

    private static void assertContains(String text, String expected,
                                       String message) {
        if (!text.contains(expected)) {
            throw new AssertionError(message + " Missing: " + expected);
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
