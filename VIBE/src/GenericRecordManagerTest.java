import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class GenericRecordManagerTest {

    public static void main(String[] args) {
        int[] failures = {0};

        runTest("Booking add, retrieve, remove, and count", failures,
                GenericRecordManagerTest::testBookings);
        runTest("Payment add, retrieve, remove, and count", failures,
                GenericRecordManagerTest::testPayments);
        runTest("Empty manager operations", failures,
                GenericRecordManagerTest::testEmptyManager);
        runTest("Map records to reusable export lines", failures,
                GenericRecordManagerTest::testMapping);
        runTest("Instance and static display methods", failures,
                GenericRecordManagerTest::testDisplay);

        if (failures[0] > 0) {
            throw new AssertionError(
                    failures[0] + " generic record manager test(s) failed.");
        }

        System.out.println("All generic record manager tests passed.");
    }

    private static void testBookings() {
        GenericRecordManager<Booking> manager = new GenericRecordManager<>();
        Booking first = booking(101, "VIBE-101");
        Booking second = booking(102, "VIBE-102");

        manager.addRecord(first);
        manager.addRecord(second);

        assertEquals(2, manager.countRecords(),
                "Both bookings should be counted.");
        assertSame(first, manager.getRecord(0),
                "The first booking should be retrievable.");
        assertSame(second, manager.getRecord(1),
                "The second booking should be retrievable.");
        assertSame(first, manager.removeRecord(0),
                "Removing a booking should return the removed record.");
        assertEquals(1, manager.countRecords(),
                "One booking should remain after removal.");
        assertSame(second, manager.getRecord(0),
                "Removing the first booking should preserve the second.");
    }

    private static void testPayments() {
        GenericRecordManager<Payment> manager = new GenericRecordManager<>();
        Payment payment = new Payment(
                201, 101, "UPI", new BigDecimal("125.50"), "SUCCESS",
                "TXN-201", LocalDateTime.of(2026, 12, 13, 10, 30));

        manager.addRecord(payment);

        assertEquals(1, manager.countRecords(),
                "The payment should be counted.");
        assertSame(payment, manager.getRecord(0),
                "The payment should be retrievable.");
        assertSame(payment, manager.removeRecord(0),
                "The payment should be returned when removed.");
        assertEquals(0, manager.countRecords(),
                "The manager should be empty after removing its payment.");
    }

    private static void testEmptyManager() {
        GenericRecordManager<Booking> manager = new GenericRecordManager<>();
        List<String> mappedRecords = manager.mapRecords(
                Booking::getBookingReference);

        manager.displayRecords(booking -> {
            throw new AssertionError("An empty manager displayed a record.");
        });

        assertEquals(0, manager.countRecords(),
                "An empty manager should have a count of zero.");
        assertTrue(mappedRecords.isEmpty(),
                "Mapping an empty manager should return an empty list.");
    }

    private static void testMapping() {
        GenericRecordManager<Booking> manager = new GenericRecordManager<>();
        manager.addRecord(booking(301, "VIBE-301"));
        manager.addRecord(booking(302, "VIBE-302"));

        List<String> exportLines = manager.mapRecords(record ->
                record.getBookingReference() + ","
                        + record.getTotalAmount());

        assertEquals(Arrays.asList("VIBE-301,125.50", "VIBE-302,125.50"),
                exportLines,
                "Mapping should preserve order and produce export-ready lines.");
    }

    private static void testDisplay() {
        GenericRecordManager<Booking> manager = new GenericRecordManager<>();
        manager.addRecord(booking(401, "VIBE-401"));
        List<String> displayed = new ArrayList<>();

        manager.displayRecords(record ->
                displayed.add(record.getBookingReference()));

        List<String> staticallyDisplayed = new ArrayList<>();
        GenericRecordManager.displayRecords(
                Arrays.asList("booking", "payment"), staticallyDisplayed::add);

        assertEquals(Arrays.asList("VIBE-401"), displayed,
                "Instance display should pass each record to its consumer.");
        assertEquals(Arrays.asList("booking", "payment"), staticallyDisplayed,
                "Static display should work with any record type.");
    }

    private static Booking booking(int id, String reference) {
        return new Booking(id, reference, 1, 2,
                new BigDecimal("125.50"), "PENDING");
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

    private static void assertSame(Object expected, Object actual,
                                   String message) {
        if (expected != actual) {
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

    private interface TestCase {
        void run() throws Exception;
    }
}
