import java.io.FileReader;
import java.io.IOException;
import java.io.PushbackReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class CsvImportService {

    private static final List<String> HEADERS = Arrays.asList(
            "event_name", "category", "description", "venue", "event_date",
            "event_time", "ticket_price", "rows", "seats_per_row");

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd")
                    .withResolverStyle(ResolverStyle.STRICT);

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm:ss")
                    .withResolverStyle(ResolverStyle.STRICT);

    private static final BigDecimal MAX_TICKET_PRICE =
            new BigDecimal("99999999.99");

    private static final String FIND_DUPLICATE_QUERY =
            "SELECT event_id FROM events "
                    + "WHERE event_name = ? AND venue = ? "
                    + "AND event_date = ? AND event_time = ? LIMIT 1";

    private static final String INSERT_EVENT_QUERY =
            "INSERT INTO events "
                    + "(event_name, category, description, venue, event_date, "
                    + "event_time, ticket_price) VALUES (?, ?, ?, ?, ?, ?, ?)";

    private static final String INSERT_SEAT_QUERY =
            "INSERT INTO seats "
                    + "(event_id, row_label, seat_number, seat_status) "
                    + "VALUES (?, ?, ?, 'AVAILABLE')";

    public int importEvents(Path csvPath) throws IOException, SQLException {
        GenericRecordManager<ImportEvent> records = readAndValidate(csvPath);
        int importedCount = 0;

        try (Connection connection = DBConnection.getConnection()) {
            connection.setAutoCommit(false);

            try {
                for (int i = 0; i < records.countRecords(); i++) {
                    ImportEvent event = records.getRecord(i);
                    try {
                        if (existsInDatabase(connection, event)) {
                            throw recordError(event.recordNumber,
                                    "duplicate event already exists in database.");
                        }
                        insertEventAndSeats(connection, event);
                        importedCount++;
                    } catch (CsvImportException failure) {
                        throw failure;
                    } catch (SQLException failure) {
                        throw recordError(event.recordNumber,
                                "database insert failed: " + failure.getMessage(),
                                failure);
                    }
                }

                connection.commit();
                return importedCount;
            } catch (IOException | SQLException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    static GenericRecordManager<ImportEvent> readAndValidate(Path csvPath)
            throws IOException {
        GenericRecordManager<ImportEvent> events =
                new GenericRecordManager<>();
        Set<String> eventKeys = new HashSet<>();

        if (!FileHandlingService.fileExists(csvPath.toString())) {
            throw new IOException("CSV file does not exist: " + csvPath);
        }

        try (FileReader fileReader =
                     new FileReader(csvPath.toFile(), StandardCharsets.UTF_8);
             CsvReader csvReader = new CsvReader(fileReader)) {
            List<String> headers = csvReader.readRecord();
            validateHeaders(headers);

            List<String> row;
            while ((row = csvReader.readRecord()) != null) {
                int recordNumber = csvReader.getRecordNumber();
                if (row.size() != HEADERS.size()) {
                    throw recordError(recordNumber,
                            "expected " + HEADERS.size() + " columns but found "
                                    + row.size() + ".");
                }

                ImportEvent event = validateEvent(row, recordNumber);
                if (!eventKeys.add(event.duplicateKey())) {
                    throw recordError(recordNumber,
                            "duplicate event in CSV.");
                }
                events.addRecord(event);
            }
        }

        return events;
    }

    private static void validateHeaders(List<String> headers)
            throws CsvImportException {
        if (headers == null) {
            throw recordError(1, "CSV file is empty; header row is required.");
        }

        if (!headers.isEmpty() && headers.get(0).startsWith("\uFEFF")) {
            headers.set(0, headers.get(0).substring(1));
        }

        if (!HEADERS.equals(headers)) {
            throw recordError(1,
                    "invalid CSV headers; expected: "
                            + String.join(",", HEADERS) + ".");
        }
    }

    private static ImportEvent validateEvent(List<String> row, int recordNumber)
            throws CsvImportException {
        String name = required(row.get(0), "event_name", recordNumber);
        String category = required(row.get(1), "category", recordNumber)
                .toUpperCase(Locale.ROOT);
        String description = emptyToNull(row.get(2).trim());
        String venue = required(row.get(3), "venue", recordNumber);
        if (name.codePointCount(0, name.length()) > 150) {
            throw recordError(recordNumber,
                    "event_name must not exceed 150 characters.");
        }
        if (venue.codePointCount(0, venue.length()) > 150) {
            throw recordError(recordNumber,
                    "venue must not exceed 150 characters.");
        }
        String dateValue = required(row.get(4), "event_date", recordNumber);
        String timeValue = required(row.get(5), "event_time", recordNumber);
        String priceValue = required(row.get(6), "ticket_price", recordNumber);
        String rowsValue = required(row.get(7), "rows", recordNumber);
        String seatsValue = required(row.get(8), "seats_per_row",
                recordNumber);

        if (!Arrays.asList("MOVIE", "CONCERT", "COMEDY").contains(category)) {
            throw recordError(recordNumber,
                    "category must be MOVIE, CONCERT, or COMEDY.");
        }

        LocalDate eventDate;
        try {
            eventDate = LocalDate.parse(dateValue, DATE_FORMAT);
        } catch (DateTimeParseException failure) {
            throw recordError(recordNumber,
                    "event_date must be a valid date in yyyy-MM-dd format.",
                    failure);
        }

        LocalTime eventTime;
        try {
            eventTime = LocalTime.parse(timeValue, TIME_FORMAT);
        } catch (DateTimeParseException failure) {
            throw recordError(recordNumber,
                    "event_time must be a valid time in HH:mm:ss format.",
                    failure);
        }

        BigDecimal ticketPrice;
        try {
            ticketPrice = new BigDecimal(priceValue);
        } catch (NumberFormatException failure) {
            throw recordError(recordNumber,
                    "ticket_price must be a valid decimal amount.", failure);
        }
        if (ticketPrice.signum() <= 0
                || ticketPrice.scale() > 2
                || ticketPrice.compareTo(MAX_TICKET_PRICE) > 0) {
            throw recordError(recordNumber,
                    "ticket_price must be greater than 0 and fit DECIMAL(10,2).");
        }

        int rowCount = parseLayoutNumber(rowsValue, "rows", 1, 26,
                recordNumber);
        int seatsPerRow = parseLayoutNumber(seatsValue, "seats_per_row",
                1, 100, recordNumber);

        return new ImportEvent(recordNumber, name, category, description, venue,
                Date.valueOf(eventDate), Time.valueOf(eventTime), ticketPrice,
                rowCount, seatsPerRow);
    }

    private static String required(String value, String field,
                                   int recordNumber)
            throws CsvImportException {
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw recordError(recordNumber, field + " is required.");
        }
        return trimmed;
    }

    private static String emptyToNull(String value) {
        return value.isEmpty() ? null : value;
    }

    private static int parseLayoutNumber(String value, String field, int min,
                                         int max, int recordNumber)
            throws CsvImportException {
        int parsed;
        try {
            parsed = Integer.parseInt(value);
        } catch (NumberFormatException failure) {
            throw recordError(recordNumber,
                    field + " must be a whole number.", failure);
        }

        if (parsed < min || parsed > max) {
            throw recordError(recordNumber, field + " must be between "
                    + min + " and " + max + ".");
        }
        return parsed;
    }

    private static boolean existsInDatabase(Connection connection,
                                            ImportEvent event)
            throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement(FIND_DUPLICATE_QUERY)) {
            statement.setString(1, event.name);
            statement.setString(2, event.venue);
            statement.setDate(3, event.eventDate);
            statement.setTime(4, event.eventTime);
            try (ResultSet results = statement.executeQuery()) {
                return results.next();
            }
        }
    }

    private static void insertEventAndSeats(Connection connection,
                                            ImportEvent event)
            throws SQLException, CsvImportException {
        int eventId;
        try (PreparedStatement statement = connection.prepareStatement(
                INSERT_EVENT_QUERY, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, event.name);
            statement.setString(2, event.category);
            statement.setString(3, event.description);
            statement.setString(4, event.venue);
            statement.setDate(5, event.eventDate);
            statement.setTime(6, event.eventTime);
            statement.setBigDecimal(7, event.ticketPrice);
            statement.executeUpdate();

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (!generatedKeys.next()) {
                    throw recordError(event.recordNumber,
                            "database did not generate an event ID.");
                }
                eventId = generatedKeys.getInt(1);
            }
        }

        try (PreparedStatement statement =
                     connection.prepareStatement(INSERT_SEAT_QUERY)) {
            for (int row = 0; row < event.rowCount; row++) {
                String rowLabel = String.valueOf((char) ('A' + row));
                for (int seat = 1; seat <= event.seatsPerRow; seat++) {
                    statement.setInt(1, eventId);
                    statement.setString(2, rowLabel);
                    statement.setInt(3, seat);
                    statement.addBatch();
                }
            }
            statement.executeBatch();
        }
    }

    private static CsvImportException recordError(int recordNumber,
                                                  String message) {
        return new CsvImportException(
                "CSV record " + recordNumber + ": " + message);
    }

    private static CsvImportException recordError(int recordNumber,
                                                  String message,
                                                  Throwable cause) {
        return new CsvImportException(
                "CSV record " + recordNumber + ": " + message, cause);
    }

    static final class ImportEvent {
        final int recordNumber;
        final String name;
        final String category;
        final String description;
        final String venue;
        final Date eventDate;
        final Time eventTime;
        final BigDecimal ticketPrice;
        final int rowCount;
        final int seatsPerRow;

        ImportEvent(int recordNumber, String name, String category,
                    String description, String venue, Date eventDate,
                    Time eventTime, BigDecimal ticketPrice, int rowCount,
                    int seatsPerRow) {
            this.recordNumber = recordNumber;
            this.name = name;
            this.category = category;
            this.description = description;
            this.venue = venue;
            this.eventDate = eventDate;
            this.eventTime = eventTime;
            this.ticketPrice = ticketPrice;
            this.rowCount = rowCount;
            this.seatsPerRow = seatsPerRow;
        }

        String duplicateKey() {
            return name.trim().toLowerCase(Locale.ROOT) + "\u0000"
                    + venue.trim().toLowerCase(Locale.ROOT) + "\u0000"
                    + eventDate + "\u0000" + eventTime;
        }
    }

    private static final class CsvImportException extends IOException {
        private static final long serialVersionUID = 1L;

        CsvImportException(String message) {
            super(message);
        }

        CsvImportException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private static final class CsvReader implements AutoCloseable {
        private final PushbackReader reader;
        private int recordNumber;

        CsvReader(FileReader reader) {
            this.reader = new PushbackReader(reader, 1);
        }

        int getRecordNumber() {
            return recordNumber;
        }

        List<String> readRecord() throws IOException {
            List<String> fields = new ArrayList<>();
            StringBuilder field = new StringBuilder();
            CsvState state = CsvState.FIELD_START;
            boolean readAnyCharacter = false;

            while (true) {
                int character = reader.read();
                if (character == -1) {
                    if (state == CsvState.QUOTED_FIELD) {
                        throw recordError(recordNumber + 1,
                                "unterminated quoted field.");
                    }
                    if (!readAnyCharacter && fields.isEmpty()
                            && field.length() == 0) {
                        return null;
                    }
                    fields.add(field.toString());
                    recordNumber++;
                    return fields;
                }

                readAnyCharacter = true;
                switch (state) {
                    case FIELD_START:
                        if (character == ',') {
                            fields.add("");
                        } else if (character == '"') {
                            state = CsvState.QUOTED_FIELD;
                        } else if (isLineBreak(character)) {
                            consumeLineFeedAfterCarriageReturn(character);
                            fields.add("");
                            recordNumber++;
                            return fields;
                        } else {
                            field.append((char) character);
                            state = CsvState.UNQUOTED_FIELD;
                        }
                        break;

                    case UNQUOTED_FIELD:
                        if (character == ',') {
                            fields.add(field.toString());
                            field.setLength(0);
                            state = CsvState.FIELD_START;
                        } else if (isLineBreak(character)) {
                            consumeLineFeedAfterCarriageReturn(character);
                            fields.add(field.toString());
                            recordNumber++;
                            return fields;
                        } else if (character == '"') {
                            throw recordError(recordNumber + 1,
                                    "quote found inside an unquoted field.");
                        } else {
                            field.append((char) character);
                        }
                        break;

                    case QUOTED_FIELD:
                        if (character == '"') {
                            state = CsvState.AFTER_QUOTED_FIELD;
                        } else {
                            field.append((char) character);
                        }
                        break;

                    case AFTER_QUOTED_FIELD:
                        if (character == '"') {
                            field.append('"');
                            state = CsvState.QUOTED_FIELD;
                        } else if (character == ',') {
                            fields.add(field.toString());
                            field.setLength(0);
                            state = CsvState.FIELD_START;
                        } else if (isLineBreak(character)) {
                            consumeLineFeedAfterCarriageReturn(character);
                            fields.add(field.toString());
                            recordNumber++;
                            return fields;
                        } else {
                            throw recordError(recordNumber + 1,
                                    "unexpected character after closing quote.");
                        }
                        break;

                    default:
                        throw new IllegalStateException(
                                "Unsupported CSV parser state.");
                }
            }
        }

        private void consumeLineFeedAfterCarriageReturn(int character)
                throws IOException {
            if (character == '\r') {
                int nextCharacter = reader.read();
                if (nextCharacter != '\n' && nextCharacter != -1) {
                    reader.unread(nextCharacter);
                }
            }
        }

        private boolean isLineBreak(int character) {
            return character == '\n' || character == '\r';
        }

        @Override
        public void close() throws IOException {
            reader.close();
        }
    }

    private enum CsvState {
        FIELD_START,
        UNQUOTED_FIELD,
        QUOTED_FIELD,
        AFTER_QUOTED_FIELD
    }
}
