import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Scanner;

public class FileManagementMenu {

    private final Scanner scanner;
    private final PrintStream output;
    private final boolean administrator;
    private final Integer customerId;
    private final MenuActions actions;
    private final BookingLookup bookingLookup;

    FileManagementMenu(Scanner scanner, PrintStream output,
                       boolean administrator, Integer customerId,
                       MenuActions actions, BookingLookup bookingLookup) {
        this.scanner = scanner;
        this.output = output;
        this.administrator = administrator;
        this.customerId = customerId;
        this.actions = actions;
        this.bookingLookup = bookingLookup;
    }

    public static void showAuthenticatedMenu(Scanner scanner) {
        showAuthenticatedMenu(scanner, System.out);
    }

    static void showAuthenticatedMenu(Scanner scanner, PrintStream output) {
        while (true) {
            output.println("\n===== FILE MANAGEMENT ACCESS =====");
            output.println("1. Administrator Login");
            output.println("2. Customer Login");
            output.println("3. Back to Main Menu");
            output.print("Enter choice: ");
            output.flush();

            if (!scanner.hasNextLine()) {
                return;
            }

            String choice = scanner.nextLine().trim();
            if ("1".equals(choice)) {
                showAdminMenu(scanner);
                return;
            }
            if ("2".equals(choice)) {
                Customer customer = CustomerLogin.login(scanner);
                if (customer != null) {
                    showCustomerMenu(scanner, customer);
                }
                return;
            }
            if ("3".equals(choice)) {
                return;
            }
            System.out.println("Invalid choice. Enter 1, 2, or 3.");
        }
    }

    private static void showAdminMenu(Scanner scanner) {
        System.out.print("Enter admin username: ");
        if (!scanner.hasNextLine()) {
            return;
        }
        String username = scanner.nextLine().trim();
        System.out.print("Enter admin password: ");
        if (!scanner.hasNextLine()) {
            return;
        }
        String password = scanner.nextLine();

        Admin admin = AdminLogin.login(username, password);
        if (admin == null) {
            System.out.println("Administrator authentication failed.");
            return;
        }

        new FileManagementMenu(scanner, System.out, true, null,
                new ServiceActions(), new JdbcBookingLookup()).run();
    }

    private static void showCustomerMenu(Scanner scanner, Customer customer) {
        new FileManagementMenu(scanner, System.out, false,
                customer.getCustomerId(), new ServiceActions(),
                new JdbcBookingLookup()).run();
    }

    void run() {
        while (true) {
            printMenu();
            output.flush();
            if (!scanner.hasNextLine()) {
                return;
            }
            String choice = scanner.nextLine().trim();

            if ("6".equals(choice)) {
                output.println("Returning to Main Menu...");
                return;
            }

            try {
                switch (choice) {
                    case "1":
                        exportEvents();
                        break;
                    case "2":
                        exportBookings();
                        break;
                    case "3":
                        importEvents();
                        break;
                    case "4":
                        generateTicket();
                        break;
                    case "5":
                        viewTicket();
                        break;
                    default:
                        output.println("Invalid choice. Enter a number from 1 to 6.");
                        break;
                }
            } catch (InvalidPathException failure) {
                output.println("Invalid file path.");
            } catch (IOException failure) {
                output.println("File operation failed: " + failure.getMessage());
            } catch (SQLException failure) {
                output.println("Database operation failed: "
                        + failure.getMessage());
            }
        }
    }

    private void printMenu() {
        output.println("\n===== FILE MANAGEMENT =====");
        if (administrator) {
            output.println("1. Export Events to CSV");
            output.println("2. Export Bookings to CSV");
            output.println("3. Import Events from CSV");
        }
        output.println("4. Generate Booking Ticket");
        output.println("5. View Generated Ticket");
        output.println("6. Back to Main Menu");
        output.print("Enter choice: ");
    }

    private void exportEvents() throws IOException, SQLException {
        if (!requireAdministrator()) {
            return;
        }
        Path path = actions.exportEvents();
        output.println("Events exported successfully: " + path);
    }

    private void exportBookings() throws IOException, SQLException {
        if (!requireAdministrator()) {
            return;
        }
        Path path = actions.exportBookings();
        output.println("Bookings exported successfully: " + path);
    }

    private void importEvents() throws IOException, SQLException {
        if (!requireAdministrator()) {
            return;
        }

        output.print("Enter CSV file path: ");
        if (!scanner.hasNextLine()) {
            return;
        }
        String inputPath = scanner.nextLine().trim();
        if (inputPath.isEmpty()) {
            output.println("CSV file path is required.");
            return;
        }

        Path csvPath = Paths.get(inputPath);
        int imported = actions.importEvents(csvPath);
        output.println("Imported " + imported + " event(s).");
    }

    private void generateTicket() throws IOException, SQLException {
        String reference = readBookingReference();
        if (reference == null) {
            return;
        }
        authorizeBooking(reference);
        Path path = actions.generateTicket(reference);
        output.println("Ticket generated successfully: " + path);
    }

    private void viewTicket() throws IOException, SQLException {
        String reference = readBookingReference();
        if (reference == null) {
            return;
        }
        authorizeBooking(reference);
        Path path = TicketGenerationService.ticketPath(
                Paths.get("data", "tickets"), reference);
        if (!actions.ticketExists(path)) {
            output.println("No generated ticket exists for this booking.");
            return;
        }
        output.println("Ticket file: " + path);
        output.println(actions.readTicket(path));
    }

    private String readBookingReference() throws IOException {
        output.print("Enter booking reference: ");
        if (!scanner.hasNextLine()) {
            return null;
        }
        String reference = scanner.nextLine().trim();
        if (reference.isEmpty()) {
            throw new IOException("Booking reference is required.");
        }
        TicketGenerationService.ticketPath(
                Paths.get("data", "tickets"), reference);
        return reference;
    }

    private void authorizeBooking(String reference)
            throws IOException, SQLException {
        BookingRecord booking = bookingLookup.findByReference(reference);
        if (booking == null) {
            throw new IOException("Booking was not found.");
        }
        if (!administrator && booking.customerId != customerId) {
            throw new IOException(
                    "Access denied: this booking does not belong to you.");
        }
        TicketGenerationService.validateBookingStatus(booking.status);
    }

    private boolean requireAdministrator() {
        if (!administrator) {
            output.println(
                    "Access denied: only authenticated administrators may export or import.");
            return false;
        }
        return true;
    }

    interface MenuActions {
        Path exportEvents() throws IOException, SQLException;

        Path exportBookings() throws IOException, SQLException;

        int importEvents(Path csvPath) throws IOException, SQLException;

        Path generateTicket(String bookingReference)
                throws IOException, SQLException;

        boolean ticketExists(Path path);

        String readTicket(Path path) throws IOException;
    }

    interface BookingLookup {
        BookingRecord findByReference(String bookingReference)
                throws SQLException;
    }

    static final class BookingRecord {
        final int customerId;
        final String status;

        BookingRecord(int customerId, String status) {
            this.customerId = customerId;
            this.status = status;
        }
    }

    private static final class ServiceActions implements MenuActions {
        private final CsvExportService csvExportService =
                new CsvExportService();
        private final CsvImportService csvImportService =
                new CsvImportService();
        private final TicketGenerationService ticketGenerationService =
                new TicketGenerationService();

        @Override
        public Path exportEvents() throws IOException, SQLException {
            return csvExportService.exportEvents();
        }

        @Override
        public Path exportBookings() throws IOException, SQLException {
            return csvExportService.exportBookings();
        }

        @Override
        public int importEvents(Path csvPath) throws IOException, SQLException {
            return csvImportService.importEvents(csvPath);
        }

        @Override
        public Path generateTicket(String bookingReference)
                throws IOException, SQLException {
            return ticketGenerationService.generateTicket(bookingReference);
        }

        @Override
        public boolean ticketExists(Path path) {
            return FileHandlingService.fileExists(path.toString());
        }

        @Override
        public String readTicket(Path path) throws IOException {
            return FileHandlingService.readText(path.toString());
        }
    }

    private static final class JdbcBookingLookup implements BookingLookup {
        private static final String BOOKING_ACCESS_QUERY =
                "SELECT customer_id, booking_status FROM bookings "
                        + "WHERE booking_reference = ?";

        @Override
        public BookingRecord findByReference(String bookingReference)
                throws SQLException {
            try (Connection connection = DBConnection.getConnection();
                 PreparedStatement statement =
                         connection.prepareStatement(BOOKING_ACCESS_QUERY)) {
                statement.setString(1, bookingReference);
                try (ResultSet results = statement.executeQuery()) {
                    if (!results.next()) {
                        return null;
                    }
                    return new BookingRecord(
                            results.getInt("customer_id"),
                            results.getString("booking_status"));
                }
            }
        }
    }
}
