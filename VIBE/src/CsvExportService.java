import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class CsvExportService {

    private static final Path EXPORT_DIRECTORY =
            Paths.get("data", "exports");

    private static final List<String> EVENT_HEADERS = Arrays.asList(
            "event_id", "event_name", "category", "description", "venue",
            "event_date", "event_time", "ticket_price", "event_status");

    private static final List<String> BOOKING_HEADERS = Arrays.asList(
            "booking_reference", "event_id", "booked_seats",
            "total_amount", "booking_status");

    private static final String EVENTS_QUERY =
            "SELECT event_id, event_name, category, description, venue, "
                    + "event_date, event_time, ticket_price, event_status "
                    + "FROM events ORDER BY event_id";

    private static final String BOOKINGS_QUERY =
            "SELECT b.booking_reference, b.event_id, "
                    + "(SELECT GROUP_CONCAT("
                    + "CONCAT(s.row_label, s.seat_number) "
                    + "ORDER BY s.row_label, s.seat_number SEPARATOR ';') "
                    + "FROM booking_seats bs "
                    + "JOIN seats s ON s.seat_id = bs.seat_id "
                    + "WHERE bs.booking_id = b.booking_id) AS booked_seats, "
                    + "b.total_amount, b.booking_status "
                    + "FROM bookings b ORDER BY b.booking_id";

    public Path exportEvents() throws SQLException, IOException {
        GenericRecordManager<List<String>> records =
                new GenericRecordManager<>();

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(EVENTS_QUERY);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                records.addRecord(Arrays.asList(
                        results.getString("event_id"),
                        results.getString("event_name"),
                        results.getString("category"),
                        results.getString("description"),
                        results.getString("venue"),
                        results.getString("event_date"),
                        results.getString("event_time"),
                        results.getString("ticket_price"),
                        results.getString("event_status")));
            }
        }

        Path outputPath = EXPORT_DIRECTORY.resolve("events.csv");
        writeCsv(outputPath, EVENT_HEADERS,
                records.mapRecords(CsvExportService::formatCsvRow));
        return outputPath;
    }

    public Path exportBookings() throws SQLException, IOException {
        GenericRecordManager<List<String>> records =
                new GenericRecordManager<>();

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(BOOKINGS_QUERY);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                records.addRecord(Arrays.asList(
                        results.getString("booking_reference"),
                        results.getString("event_id"),
                        results.getString("booked_seats"),
                        results.getString("total_amount"),
                        results.getString("booking_status")));
            }
        }

        Path outputPath = EXPORT_DIRECTORY.resolve("bookings.csv");
        writeCsv(outputPath, BOOKING_HEADERS,
                records.mapRecords(CsvExportService::formatCsvRow));
        return outputPath;
    }

    static String formatCsvRow(List<String> values) {
        List<String> escapedValues = new ArrayList<>(values.size());
        for (String value : values) {
            escapedValues.add(formatCsvField(value));
        }
        return String.join(",", escapedValues);
    }

    static void writeCsv(Path outputPath, List<String> headers,
                         List<String> rows) throws IOException {
        Path parent = outputPath.toAbsolutePath().getParent();
        if (parent != null) {
            FileHandlingService.createDirectory(parent.toString());
        }

        try (FileWriter writer =
                     new FileWriter(outputPath.toFile(),
                             StandardCharsets.UTF_8)) {
            writer.write(formatCsvRow(headers));
            writer.write(System.lineSeparator());
            for (String row : rows) {
                writer.write(row);
                writer.write(System.lineSeparator());
            }
        }
    }

    private static String formatCsvField(String value) {
        String safeValue = value == null ? "" : protectSpreadsheetFormula(value);
        return "\"" + safeValue.replace("\"", "\"\"") + "\"";
    }

    private static String protectSpreadsheetFormula(String value) {
        int firstNonWhitespace = 0;
        while (firstNonWhitespace < value.length()) {
            char character = value.charAt(firstNonWhitespace);
            if (!Character.isWhitespace(character) && character != '\uFEFF') {
                break;
            }
            firstNonWhitespace++;
        }

        if (firstNonWhitespace < value.length()
                && "=+-@".indexOf(value.charAt(firstNonWhitespace)) >= 0) {
            return "'" + value;
        }
        return value;
    }
}
