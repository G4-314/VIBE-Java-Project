import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class FileManagementMenuTest {

    public static void main(String[] args) throws IOException {
        Path root = Files.createTempDirectory("vibe-file-menu-test-");
        int[] failures = {0};

        try {
            runTest("Menu navigation returns to caller", failures,
                    () -> testNavigation());
            runTest("Authentication menu displays before waiting for input",
                    failures, () -> testAuthenticationPromptIsImmediate());
            runTest("File menu displays before waiting for menu choice",
                    failures, () -> testOperationsPromptIsImmediate());
            runTest("Invalid menu choices are handled", failures,
                    () -> testInvalidInputs());
            runTest("Admin-only operations are restricted for customers",
                    failures, () -> testCustomerRestrictions());
            runTest("Customers can access only their own tickets", failures,
                    () -> testTicketOwnership());
            runTest("Authenticated admin can export and import", failures,
                    () -> testAdminOperations(root));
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

    private static void testAuthenticationPromptIsImmediate()
            throws Exception {
        PipedInputStream input = new PipedInputStream();
        PipedOutputStream userInput = new PipedOutputStream(input);
        PromptOutputStream promptOutput = new PromptOutputStream(
                "Enter choice: ");
        PrintStream output = new PrintStream(promptOutput, true,
                StandardCharsets.UTF_8);
        Scanner scanner = new Scanner(input, StandardCharsets.UTF_8);

        Thread menuThread = new Thread(() ->
                FileManagementMenu.showAuthenticatedMenu(scanner, output));
        menuThread.start();

        boolean promptDisplayed = promptOutput.awaitPrompt();
        userInput.write("3\n".getBytes(StandardCharsets.UTF_8));
        userInput.flush();
        userInput.close();
        menuThread.join(TimeUnit.SECONDS.toMillis(2));

        assertTrue(promptDisplayed,
                "Authentication prompt was not displayed before input was read.");
        assertTrue(!menuThread.isAlive(),
                "Authentication menu did not return after selecting Back.");
        assertContains(promptOutput.output(),
                "===== FILE MANAGEMENT ACCESS =====",
                "Authentication menu heading was not rendered.");
        scanner.close();
        output.close();
    }

    private static void testOperationsPromptIsImmediate() throws Exception {
        PipedInputStream input = new PipedInputStream();
        PipedOutputStream userInput = new PipedOutputStream(input);
        PromptOutputStream promptOutput = new PromptOutputStream(
                "Enter choice: ");
        PrintStream output = new PrintStream(promptOutput, true,
                StandardCharsets.UTF_8);
        Scanner scanner = new Scanner(input, StandardCharsets.UTF_8);
        FileManagementMenu menu = new FileManagementMenu(
                scanner, output, true, null, new FakeActions(),
                reference -> null);

        Thread menuThread = new Thread(menu::run);
        menuThread.start();

        boolean promptDisplayed = promptOutput.awaitPrompt();
        userInput.write("6\n".getBytes(StandardCharsets.UTF_8));
        userInput.flush();
        userInput.close();
        menuThread.join(TimeUnit.SECONDS.toMillis(2));

        assertTrue(promptDisplayed,
                "File menu prompt was not displayed before input was read.");
        assertTrue(!menuThread.isAlive(),
                "File menu did not return after selecting Back.");
        assertContains(promptOutput.output(), "1. Export Events to CSV",
                "File menu options were not rendered.");
        scanner.close();
        output.close();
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
        assertNotContains(harness.output(), "1. Export Events to CSV",
                "Customer menu displayed event export.");
        assertNotContains(harness.output(), "2. Export Bookings to CSV",
                "Customer menu displayed booking export.");
        assertNotContains(harness.output(), "3. Import Events from CSV",
                "Customer menu displayed event import.");
        assertContains(harness.output(), "4. Generate Booking Ticket",
                "Customer menu did not display ticket generation.");
        assertContains(harness.output(), "5. View Generated Ticket",
                "Customer menu did not display ticket viewing.");
        assertContains(harness.output(), "6. Back to Main Menu",
                "Customer menu did not display the back option.");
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

    private static void testTicketOwnership() {
        Harness generateOther = menu("4\nVIBE-OWNED1\n6\n", false, 7,
                new FileManagementMenu.BookingRecord(8, "CONFIRMED"));
        generateOther.menu.run();

        assertEquals(0, generateOther.actions.generateTicketCalls.get(),
                "A customer generated a ticket for another customer's booking.");
        assertContains(generateOther.output(), "does not belong to you",
                "Ticket-generation ownership denial was not reported.");

        Harness viewOther = menu("5\nVIBE-OWNED1\n6\n", false, 7,
                new FileManagementMenu.BookingRecord(8, "CONFIRMED"));
        viewOther.menu.run();

        assertEquals(0, viewOther.actions.ticketExistsCalls.get(),
                "A customer accessed another customer's ticket file.");
        assertEquals(0, viewOther.actions.readTicketCalls.get(),
                "A customer read another customer's ticket.");
        assertContains(viewOther.output(), "does not belong to you",
                "Ticket-view ownership denial was not reported.");

        Harness ownTickets = menu("4\nVIBE-OWNED1\n5\nVIBE-OWNED1\n6\n",
                false, 7,
                new FileManagementMenu.BookingRecord(7, "CONFIRMED"));
        ownTickets.menu.run();

        assertEquals(1, ownTickets.actions.generateTicketCalls.get(),
                "A customer could not generate their own ticket.");
        assertEquals(1, ownTickets.actions.ticketExistsCalls.get(),
                "A customer could not check for their own ticket.");
        assertEquals(1, ownTickets.actions.readTicketCalls.get(),
                "A customer could not read their own ticket.");
    }

    private static void testCurrentStatus() {
        Harness pendingGenerate = menu("4\nVIBE-PENDING1\n6\n", false, 7,
                new FileManagementMenu.BookingRecord(7, "PENDING"));
        pendingGenerate.menu.run();
        assertEquals(0, pendingGenerate.actions.generateTicketCalls.get(),
                "A pending booking generated a ticket.");
        assertContains(pendingGenerate.output(), "pending",
                "Pending booking generation was not explained.");

        Harness pendingView = menu("5\nVIBE-PENDING1\n6\n", false, 7,
                new FileManagementMenu.BookingRecord(7, "PENDING"));
        pendingView.menu.run();
        assertEquals(0, pendingView.actions.ticketExistsCalls.get(),
                "A pending booking exposed a ticket file.");
        assertEquals(0, pendingView.actions.readTicketCalls.get(),
                "A pending booking exposed ticket contents.");

        Harness cancelledGenerate = menu("4\nVIBE-CANCEL1\n6\n", false, 7,
                new FileManagementMenu.BookingRecord(7, "CANCELLED"));
        cancelledGenerate.menu.run();
        assertEquals(0, cancelledGenerate.actions.generateTicketCalls.get(),
                "A cancelled booking generated a ticket.");

        Harness cancelledView = menu("5\nVIBE-CANCEL1\n6\n", false, 7,
                new FileManagementMenu.BookingRecord(7, "CANCELLED"));
        cancelledView.menu.run();
        assertEquals(0, cancelledView.actions.ticketExistsCalls.get(),
                "A cancelled booking exposed a ticket file.");
        assertEquals(0, cancelledView.actions.readTicketCalls.get(),
                "A cancelled booking exposed ticket contents.");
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

    private static void assertNotContains(String text, String unexpected,
                                          String message) {
        if (text.contains(unexpected)) {
            throw new AssertionError(message + " Unexpected: " + unexpected);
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

    private static final class PromptOutputStream
            extends ByteArrayOutputStream {
        private final String prompt;
        private final CountDownLatch promptWritten = new CountDownLatch(1);

        PromptOutputStream(String prompt) {
            this.prompt = prompt;
        }

        @Override
        public synchronized void write(int value) {
            super.write(value);
            checkPrompt();
        }

        @Override
        public synchronized void write(byte[] buffer, int offset, int length) {
            super.write(buffer, offset, length);
            checkPrompt();
        }

        boolean awaitPrompt() throws InterruptedException {
            return promptWritten.await(2, TimeUnit.SECONDS);
        }

        synchronized String output() {
            return toString(StandardCharsets.UTF_8);
        }

        private void checkPrompt() {
            if (toString(StandardCharsets.UTF_8).contains(prompt)) {
                promptWritten.countDown();
            }
        }
    }

    private static final class FakeActions
            implements FileManagementMenu.MenuActions {
        final AtomicInteger exportEventsCalls = new AtomicInteger();
        final AtomicInteger exportBookingsCalls = new AtomicInteger();
        final AtomicInteger importEventsCalls = new AtomicInteger();
        final AtomicInteger generateTicketCalls = new AtomicInteger();
        final AtomicInteger ticketExistsCalls = new AtomicInteger();
        final AtomicInteger readTicketCalls = new AtomicInteger();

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
            readTicketCalls.incrementAndGet();
            return "test ticket";
        }
    }

    private interface TestCase {
        void run() throws Exception;
    }
}
