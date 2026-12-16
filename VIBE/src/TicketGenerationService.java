import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;

public class TicketGenerationService {

    private static final Path TICKET_DIRECTORY =
            Paths.get("data", "tickets");

    private static final Pattern SAFE_REFERENCE =
            Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,29}");

    private static final Pattern RESERVED_WINDOWS_NAME =
            Pattern.compile("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])");

    private static final String BOOKING_DETAILS_QUERY =
            "SELECT b.booking_reference, c.full_name AS customer_name, "
                    + "e.event_name, e.category, e.venue, e.event_date, "
                    + "e.event_time, b.total_amount, b.booking_status, "
                    + "s.seat_id, s.row_label, s.seat_number, "
                    + "bs.ticket_price AS booked_ticket_price "
                    + "FROM bookings b "
                    + "JOIN customers c ON c.customer_id = b.customer_id "
                    + "JOIN events e ON e.event_id = b.event_id "
                    + "LEFT JOIN booking_seats bs "
                    + "ON bs.booking_id = b.booking_id "
                    + "LEFT JOIN seats s ON s.seat_id = bs.seat_id "
                    + "WHERE b.booking_reference = ? "
                    + "ORDER BY s.row_label, s.seat_number";

    public Path generateTicket(String bookingReference)
            throws SQLException, IOException {
        Path outputPath = ticketPath(TICKET_DIRECTORY, bookingReference);
        TicketDetails ticket =
                requireTicketFound(loadTicket(bookingReference));

        validateBookingStatus(ticket.bookingStatus);
        if (ticket.seats.countRecords() == 0) {
            throw new IOException(
                    "Confirmed booking has no reserved seats; ticket was not generated.");
        }

        writeTicket(outputPath, formatTicket(ticket));
        return outputPath;
    }

    static TicketDetails requireTicketFound(TicketDetails ticket)
            throws IOException {
        if (ticket == null) {
            throw new IOException("Booking was not found.");
        }
        return ticket;
    }

    private TicketDetails loadTicket(String bookingReference)
            throws SQLException {
        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(BOOKING_DETAILS_QUERY)) {
            statement.setString(1, bookingReference);

            try (ResultSet results = statement.executeQuery()) {
                TicketDetails ticket = null;
                while (results.next()) {
                    if (ticket == null) {
                        ticket = new TicketDetails(
                                results.getString("booking_reference"),
                                results.getString("customer_name"),
                                results.getString("event_name"),
                                results.getString("category"),
                                results.getString("venue"),
                                results.getString("event_date"),
                                results.getString("event_time"),
                                results.getBigDecimal("total_amount"),
                                results.getString("booking_status"));
                    }

                    if (results.getObject("seat_id") != null) {
                        ticket.seats.addRecord(new TicketSeat(
                                results.getString("row_label")
                                        + results.getInt("seat_number"),
                                results.getBigDecimal("booked_ticket_price")));
                    }
                }
                return ticket;
            }
        }
    }

    static void validateBookingStatus(String status) throws IOException {
        if (!"CONFIRMED".equals(status)) {
            if ("PENDING".equals(status)) {
                throw new IOException(
                        "Booking is pending; tickets are generated only for confirmed bookings.");
            }
            if ("CANCELLED".equals(status)) {
                throw new IOException(
                        "Booking is cancelled; tickets cannot be generated.");
            }
            throw new IOException(
                    "Booking status is not confirmed; ticket was not generated.");
        }
    }

    static Path ticketPath(Path directory, String bookingReference)
            throws IOException {
        if (bookingReference == null
                || !SAFE_REFERENCE.matcher(bookingReference).matches()
                || RESERVED_WINDOWS_NAME.matcher(bookingReference).matches()) {
            throw new IOException(
                    "Booking reference is not safe for a ticket filename.");
        }

        Path normalizedDirectory = directory.toAbsolutePath().normalize();
        Path outputPath = normalizedDirectory
                .resolve(bookingReference + ".txt").normalize();
        if (!normalizedDirectory.equals(outputPath.getParent())) {
            throw new IOException(
                    "Ticket filename would escape the ticket directory.");
        }
        return outputPath;
    }

    static String formatTicket(TicketDetails ticket) {
        StringBuilder text = new StringBuilder();
        text.append("VIBE EVENT TICKET").append(System.lineSeparator());
        text.append("Booking Reference: ")
                .append(ticket.bookingReference).append(System.lineSeparator());
        text.append("Customer Name: ")
                .append(ticket.customerName).append(System.lineSeparator());
        text.append("Event: ").append(ticket.eventName)
                .append(System.lineSeparator());
        text.append("Category: ").append(ticket.category)
                .append(System.lineSeparator());
        text.append("Venue: ").append(ticket.venue)
                .append(System.lineSeparator());
        text.append("Date: ").append(ticket.eventDate)
                .append(System.lineSeparator());
        text.append("Time: ").append(ticket.eventTime)
                .append(System.lineSeparator());
        text.append("Booking Status: ").append(ticket.bookingStatus)
                .append(System.lineSeparator());
        text.append(System.lineSeparator());
        text.append("Reserved Seats").append(System.lineSeparator());

        List<String> seatLines = ticket.seats.mapRecords(seat ->
                seat.label + " - Ticket Price: Rs. " + seat.ticketPrice);
        for (String seatLine : seatLines) {
            text.append(seatLine).append(System.lineSeparator());
        }

        text.append("Total Amount: Rs. ").append(ticket.totalAmount)
                .append(System.lineSeparator());
        return text.toString();
    }

    static void writeTicket(Path outputPath, String ticketText)
            throws IOException {
        Path parent = outputPath.toAbsolutePath().getParent();
        if (parent != null) {
            FileHandlingService.createDirectory(parent.toString());
        }

        try (FileWriter writer =
                     new FileWriter(outputPath.toFile(),
                             StandardCharsets.UTF_8)) {
            writer.write(ticketText);
        }
    }

    static final class TicketDetails {
        final String bookingReference;
        final String customerName;
        final String eventName;
        final String category;
        final String venue;
        final String eventDate;
        final String eventTime;
        final BigDecimal totalAmount;
        final String bookingStatus;
        final GenericRecordManager<TicketSeat> seats =
                new GenericRecordManager<>();

        TicketDetails(String bookingReference, String customerName,
                      String eventName, String category, String venue,
                      String eventDate, String eventTime,
                      BigDecimal totalAmount, String bookingStatus) {
            this.bookingReference = bookingReference;
            this.customerName = customerName;
            this.eventName = eventName;
            this.category = category;
            this.venue = venue;
            this.eventDate = eventDate;
            this.eventTime = eventTime;
            this.totalAmount = totalAmount;
            this.bookingStatus = bookingStatus;
        }
    }

    static final class TicketSeat {
        final String label;
        final BigDecimal ticketPrice;

        TicketSeat(String label, BigDecimal ticketPrice) {
            this.label = label;
            this.ticketPrice = ticketPrice;
        }
    }
}
