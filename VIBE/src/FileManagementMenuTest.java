import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;

public class FileManagementMenuTest {

    public static void main(String[] args) throws IOException {
        Path root = Files.createTempDirectory("vibe-file-menu-test-");
        int[] failures = {0};

        try {
            runTest("Menu navigation returns to caller", failures,
                    () -> testNavigation());
            runTest("Invalid menu choices are handled", failures,
                    () -> testInvalidInputs());
            runTest("Admin-only operations are restricted for customers",
                    failures, () -> testCustomerRestrictions());
            runTest("Authenticated admin can export and import", failures,
                    () -> testAdminOperations(root));
            runTest("Customer booking ownership is enforced", failures,
                    () -> testBookingOwnership());
            runTest("Booking status is checked before ticket access",
                    failures, () -> testCurrentStatus());
            runTest("Invalid paths and references are reported", failures,
                    () -> testInvalidPathAndReference());
        } finally {
            deleteTree(root);
        }

        if (failures[0] > 0) {
            throw new AssertionError(
                    failures[0] + " file management menu test(s) failed.");
        }

        System.out.println("All file management menu tests passed.");
    }

    private static void testNavigation() {
        Harness harness = menu("6\n", true, null,
                new FileManagementMenu.BookingRecord(7, "CONFIRMED"));
        harness.menu.run();

        assertContains(harness.output(), "6. Back to Main Menu",
                "Menu did not display the back option.");
        assertContains(harness.output(), "Returning to Main Menu",
                "Menu did not return to its caller.");
    }

    private static void testInvalidInputs() {
        Harness harness = menu("bad\n9\n6\n", true, null,
                new FileManagementMenu.BookingRecord(7, "CONFIRMED"));
        harness.menu.run();

        assertEquals(2, countOccurrences(harness.output(), "Invalid choice"),
                "Invalid choices were not reported.");
    }

    private static void testCustomerRestrictions() {
        Harness harness = menu("1\n2\n3\n6\n", false, 7,
                new FileManagementMenu.BookingRecord(7, "CONFIRMED"));
        harness.menu.run();

        assertEquals(0, harness.actions.exportEventsCalls.get(),
                "Customer was allowed to export events.");
        assertEquals(0, harness.actions.exportBookingsCalls.get(),
                "Customer was allowed to export bookings.");
        assertEquals(0, harness.actions.importEventsCalls.get(),
                "Customer was allowed to import events.");
        assertEquals(3,
                countOccurrences(harness.output(), "Access denied"),
                "Customer was not clearly denied admin-only operations.");
    }

    private static void testAdminOperations(Path root) {
        Path csv = root.resolve("input.csv");
        Harness harness = menu("1\n2\n3\n" + csv + "\n6\n", true, null,
                new FileManagementMenu.BookingRecord(7, "CONFIRMED"));
        harness.menu.run();

        assertEquals(1, harness.actions.exportEventsCalls.get(),
                "Administrator event export was not invoked.");
        assertEquals(1, harness.actions.exportBookingsCalls.get(),
                "Administrator booking export was not invoked.");
        assertEquals(1, harness.actions.importEventsCalls.get(),
                "Administrator CSV import was not invoked.");
        assertContains(harness.output(), "Imported 2 event(s)",
                "Import success was not reported.");
    }

    private static void testBookingOwnership() {
        Harness harness = menu("4\nVIBE-OWNED1\n6\n", false, 7,
                new FileManagementMenu.BookingRecord(8, "CONFIRMED"));
        harness.menu.run();

        assertEquals(0, harness.actions.generateTicketCalls.get(),
                "A customer generated a ticket for another customer's booking.");
        assertContains(harness.output(), "does not belong to you",
                "Ownership denial was not reported.");
    }

    private static void testCurrentStatus() {
        Harness pending = menu("5\nVIBE-PENDING1\n6\n", false, 7,
                new FileManagementMenu.BookingRecord(7, "PENDING"));
        pending.menu.run();
        assertEquals(0, pending.actions.ticketExistsCalls.get(),
                "Ticket file was accessed before current status validation.");
        assertContains(pending.output(), "pending",
                "Pending booking was not explained.");

        Harness cancelled = menu("4\nVIBE-CANCEL1\n6\n", false, 7,
                new FileManagementMenu.BookingRecord(7, "CANCELLED"));
        cancelled.menu.run();
        assertEquals(0, cancelled.actions.generateTicketCalls.get(),
                "A cancelled booking generated a ticket.");
    }

    private static void testInvalidPathAndReference() {
        Harness badPath = menu("3\nbad\u0000path\n6\n", true, null,
                new FileManagementMenu.BookingRecord(7, "CONFIRMED"));
        badPath.menu.run();
        assertContains(badPath.output(), "Invalid file path",
                "Invalid CSV paths were not handled.");

        Harness badReference = menu("4\n../outside\n6\n", false, 7,
                new FileManagementMenu.BookingRecord(7, "CONFIRMED"));
        badReference.menu.run();
        assertEquals(0, badReference.bookingLookups.get(),
                "Unsafe booking reference reached the booking lookup.");
        assertContains(badReference.output(), "not safe",
                "Unsafe booking reference was not reported.");
    }

    private static Harness menu(String input, boolean administrator,
                                Integer customerId,
                                FileManagementMenu.BookingRecord booking) {
        Scanner scanner = new Scanner(input);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes);
        FakeActions actions = new FakeActions();
        AtomicInteger lookups = new AtomicInteger();
        FileManagementMenu.BookingLookup lookup = reference -> {
            lookups.incrementAndGet();
            return booking;
        };
        FileManagementMenu menu = new FileManagementMenu(
                scanner, output, administrator, customerId, actions, lookup);
        return new Harness(menu, actions, bytes, lookups);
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
        try (java.util.stream.Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(
                    java.util.Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static final class Harness {
        final FileManagementMenu menu;
        final FakeActions actions;
        final ByteArrayOutputStream outputBytes;
        final AtomicInteger bookingLookups;

        Harness(FileManagementMenu menu, FakeActions actions,
                ByteArrayOutputStream outputBytes, AtomicInteger bookingLookups) {
            this.menu = menu;
            this.actions = actions;
            this.outputBytes = outputBytes;
            this.bookingLookups = bookingLookups;
        }

        String output() {
            return outputBytes.toString();
        }
    }

    private static final class FakeActions
            implements FileManagementMenu.MenuActions {
        final AtomicInteger exportEventsCalls = new AtomicInteger();
        final AtomicInteger exportBookingsCalls = new AtomicInteger();
        final AtomicInteger importEventsCalls = new AtomicInteger();
        final AtomicInteger generateTicketCalls = new AtomicInteger();
        final AtomicInteger ticketExistsCalls = new AtomicInteger();

        @Override
        public Path exportEvents() {
            exportEventsCalls.incrementAndGet();
            return Path.of("data", "exports", "events.csv");
        }

        @Override
        public Path exportBookings() {
            exportBookingsCalls.incrementAndGet();
            return Path.of("data", "exports", "bookings.csv");
        }

        @Override
        public int importEvents(Path csvPath) {
            importEventsCalls.incrementAndGet();
            return 2;
        }

        @Override
        public Path generateTicket(String bookingReference) {
            generateTicketCalls.incrementAndGet();
            return Path.of("data", "tickets", bookingReference + ".txt");
        }

        @Override
        public boolean ticketExists(Path path) {
            ticketExistsCalls.incrementAndGet();
            return true;
        }

        @Override
        public String readTicket(Path path) {
            return "test ticket";
        }
    }

    private interface TestCase {
        void run() throws Exception;
    }
}
