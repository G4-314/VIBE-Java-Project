# Member 3: File Handling, Generics, CSV, and Tickets

## Project overview

VIBE is a Java command-line event booking application backed by MySQL. The
application manages events, seats, customers, bookings, payments, and reports.
Member 3's Phase 7 work adds reusable file operations, generic record storage,
CSV import/export, and booking ticket generation and viewing.

## Member 3 responsibilities

- Implement reusable text and binary file operations.
- Apply Java generics to reusable record collections.
- Import event data from CSV with validation, duplicate checks, seat creation,
  and transaction rollback.
- Export event and booking data to CSV.
- Generate and view booking tickets while enforcing customer ownership and
  booking-status rules.
- Add automated coverage for file handling, CSV behavior, menu authorization,
  and ticket behavior.

## Implemented features

- UTF-8 text file read, write, and append helpers; nested directory creation;
  safe buffered binary copy; and file existence checks.
- `StreamTokenizer`-based ticket text token summaries.
- A generic record manager used for booking, payment, import, export, and
  ticket-seat records.
- Event and booking CSV exports with quoted fields and spreadsheet-formula
  protection.
- CSV event import with structural and value validation, duplicate rejection,
  transactional writes, and generated seat rows.
- UTF-8 TXT booking tickets containing customer, event, seat, and price
  details.
- Role-aware file menu: administrators see options 1–6; customers see only
  options 4–6. Authorization checks remain in the operation handlers.

## File handling and streams

`FileHandlingService` centralizes common filesystem work. It creates parent
directories as needed, checks path existence, reads and writes UTF-8 text, and
appends UTF-8 text. Its try-with-resources blocks close streams on success and
failure.

- **`FileReader` / `FileWriter`:** Character streams for text. The service
  reads and writes with UTF-8; writes and appends create parent directories.
  CSV and ticket generation also use `FileWriter` with UTF-8.
- **`FileInputStream` / `FileOutputStream`:** Byte streams used by file copy.
  Copying uses an 8 KiB buffer and rejects a source and destination that
  normalize to the same path.
- **`StreamTokenizer`:** Reads ticket text and emits `WORD`, `NUMBER`,
  `QUOTED`, and `SYMBOL` entries. It is a summary/tokenization utility, not
  the CSV parser.
- **Resource management:** File and JDBC resources use try-with-resources.

## Generics and `GenericRecordManager`

`GenericRecordManager<T>` stores typed records in a list and provides add,
indexed get/remove, count, mapping, and display operations. Its mapping method
uses `Function<? super T, ? extends R>`; display accepts consumers with
contravariant input types. This permits the same collection operations to
serve different domain record types without raw collections or unchecked
casts.

## CSV workflows

### Event import

`CsvImportService` reads a UTF-8 CSV with a state-machine parser that supports
quoted fields, doubled quote escaping, embedded newlines, and LF/CRLF/CR line
breaks. It checks the header and column count, required values, category,
date/time formats, price range and scale, and seat-layout limits. It rejects
duplicate event keys within the file before database writes.

After parsing and validation, it disables auto-commit and processes records in
one transaction. It checks for existing events by name, venue, date, and time,
inserts each event with prepared statements, obtains its generated event ID,
and batch-inserts the requested seats. Any insert or duplicate failure rolls
back the transaction; rollback errors are attached as suppressed exceptions.

The supported categories are `MOVIE`, `CONCERT`, and `COMEDY`; row counts are
1–26 and seats per row are 1–100. Generated row labels run from `A` onward,
and imported seats start as `AVAILABLE`.

### Event and booking export

`CsvExportService` uses fixed `data/exports/events.csv` and
`data/exports/bookings.csv` paths. Event export selects event fields in event
ID order. Booking export uses a prepared static query with left joins and
ordered seat rows, then groups those rows in Java by booking ID. This avoids
SQL `GROUP_CONCAT` length truncation and retains bookings with no seats.
Booking ID is a grouping key and is not one of the exported CSV columns.

All CSV fields are quoted; internal quotes are doubled. Nulls become empty
fields. Values beginning with `=`, `+`, `-`, or `@` (after leading whitespace
or a BOM) are prefixed to mitigate spreadsheet formula injection.

### Sample CSV formats

Event import expects exactly this header and column order:

```csv
event_name,category,description,venue,event_date,event_time,ticket_price,rows,seats_per_row
"Sample Concert",CONCERT,"Live performance","Main Hall",2027-06-18,19:30:00,50.00,3,5
```

Event export uses:

```csv
event_id,event_name,category,description,venue,event_date,event_time,ticket_price,event_status
```

Booking export uses:

```csv
booking_reference,event_id,booked_seats,total_amount,booking_status
```

Values in actual generated exports are quoted, including headers.

## Transaction management and duplicate validation

Input validation and file-local duplicate detection happen before the database
transaction begins. Database duplicate lookup and event/seat inserts then run
inside one transaction. A failure during any record rolls back all database
changes from that import operation.

The duplicate identity is event name, venue, date, and time; file-local
comparisons normalize name and venue to lowercase. The database schema does
not define a unique constraint for that event identity. Consequently, the
application-level lookup can race with a concurrent insert; a database unique
constraint would be needed to enforce this invariant across concurrent
clients.

## Ticket generation and reading

`TicketGenerationService` loads a booking, customer, event, and its booked
seats using a parameterized booking-reference query. It writes one UTF-8 TXT
file per booking under `data/tickets`, including the booking reference,
customer name, event details, seat labels, historical seat prices, and total.
Confirmed bookings with no reserved seats are rejected.

Ticket references must match a restricted alphanumeric/underscore/hyphen
pattern, cannot be reserved Windows device names, and are normalized against
the ticket directory to prevent path traversal. `FileManagementMenu` checks
the booking before generating or reading a ticket. It checks ownership for
customers and status for all users before touching ticket actions or files.
Only `CONFIRMED` bookings qualify; `PENDING` and `CANCELLED` bookings cannot
generate or expose a ticket.

## Administrator and customer authorization

The authenticated file menu presents these existing options to
administrators:

1. Export Events to CSV
2. Export Bookings to CSV
3. Import Events from CSV
4. Generate Booking Ticket
5. View Generated Ticket
6. Back to Main Menu

Customers see only options 4, 5, and 6. The menu's display filtering is not
the security boundary: handlers for options 1–3 still call the administrator
check, so manually entering those option numbers is denied. For ticket
operations, the booking lookup binds a reference to its customer ID and
status. A customer cannot generate or read a different customer's ticket.

## File-wise implementation

| File | Responsibility |
| --- | --- |
| `src/FileHandlingService.java` | UTF-8 text, directory, tokenizer, and buffered byte-copy helpers. |
| `src/GenericRecordManager.java` | Generic record storage, mapping, and display. |
| `src/CsvImportService.java` | CSV parsing, validation, duplicate checks, transaction, event inserts, and seat batches. |
| `src/CsvExportService.java` | Event and booking queries, seat-row aggregation, CSV escaping, and UTF-8 export writing. |
| `src/TicketGenerationService.java` | Booking detail loading, status and filename validation, ticket formatting, and ticket writing. |
| `src/FileManagementMenu.java` | Role-specific menu display, admin-only operation checks, booking ownership checks, and ticket viewing. |
| `src/FileHandlingServiceTest.java` | File helpers, tokenizer behavior, copy, errors, and resource closure. |
| `src/GenericRecordManagerTest.java` | Generic storage and mapping behavior. |
| `src/CsvExportServiceTest.java` | CSV escaping, formula safety, UTF-8 writing, aggregation, and populated booking projection. |
| `src/CsvImportServiceTest.java` | Parser and event validation coverage. |
| `src/TicketGenerationServiceTest.java` | Ticket formatting, filename safety, file writing, and booking statuses. |
| `src/FileManagementMenuTest.java` | Menu authorization, customer ownership, status gates, and navigation. |

## Compilation and execution

The verified environment used OpenJDK `javac` and `java` 17.0.12. From
PowerShell at the repository root, compile all project sources into a temporary
directory without writing class files into the repository:

```powershell
Set-Location VIBE
$out = Join-Path $env:TEMP 'vibe-classes'
New-Item -ItemType Directory -Force -Path $out | Out-Null
$sources = Get-ChildItem src -Filter *.java | ForEach-Object { $_.FullName }
javac -Xlint:unchecked -cp 'lib/*' -d $out $sources
```

Run an individual non-interactive test main with:

```powershell
java -cp "$out;lib/*" CsvExportServiceTest
```

The application entry point is `App`. It requires the MySQL schema in
`database/vibe_database.sql`, the MySQL Connector/J jar in `lib`, a running
local MySQL instance, and a database password supplied at runtime. Start it
from the `VIBE` directory with `java -cp "bin;lib/*" App` after compiling to
`bin`. `App` currently reads the password through `Scanner`; this direct
prompt is not masked. `src/SecurePhase7AppRunner.java` is a local masked-prompt
testing utility and is intentionally excluded from Git; it is not required
for compilation or the automated tests.

## Automated test results

Verified with Java 17.0.12 after compiling the full `src` tree using
`javac -Xlint:unchecked -cp 'lib/*'`. Compilation succeeded with no unchecked
lint diagnostics. Each test class was executed separately:

| Test class | Passed | Failed |
| --- | ---: | ---: |
| `FileHandlingServiceTest` | 7 | 0 |
| `GenericRecordManagerTest` | 5 | 0 |
| `CsvExportServiceTest` | 7 | 0 |
| `CsvImportServiceTest` | 10 | 0 |
| `TicketGenerationServiceTest` | 7 | 0 |
| `FileManagementMenuTest` | 9 | 0 |
| **Total** | **45** | **0** |

The interactive `SeatTest` is excluded from this automated count. Booking
export regression coverage uses synthetic local data with booking ID 11,
two seats, and no database connection or customer contact data. It verifies
the produced CSV file and grouping projection, not a live MySQL export.
Menu tests also verify that pending and cancelled bookings cannot trigger
ticket generation, file existence checks, or ticket reads, and that
cross-customer ticket operations are rejected before ticket access.

## Manual integration results

The project owner previously reported all 12 manual integration checklist
items passed. Reported live scenarios included:

- Event and booking CSV exports, and transactional CSV event import.
- Automatic generation of 15 seats and rejection of a duplicate event.
- Customer registration, booking creation, and payment confirmation.
- TXT ticket generation and viewing.
- Administrator and customer authentication.
- Denial of all three administrative CSV operations for customers.
- Customer generation and viewing of their own tickets.

These are prior reported live integration results, not re-executed by the
offline Java 17 test run documented above.

## Known limitations and remaining defects

- `CustomerRegistration.register` reads name, email, and phone with
  `Scanner.nextLine()` and stores the values without trimming. Leading or
  trailing whitespace can therefore persist and affect later matching or
  validation. Recommended fix: trim and validate name, email, and phone before
  constructing the customer; preserve the password exactly as entered because
  whitespace may be intentional.
- Event identity duplicate enforcement is an application-level lookup, not a
  database unique constraint; concurrent imports can race.
- Imports and exports currently retain records in memory before completion.
  Very large CSV files may consume substantial memory.
- Export files use fixed names and are overwritten on the next export.
- `App` reads the database password from an ordinary `Scanner` prompt, which
  does not mask terminal input. Avoid shared terminals and never commit or
  paste credentials; use the local masked runner when appropriate.
- The database connection URL and username are defined in `DBConnection`.
  The password is supplied at runtime; do not add it to source files,
  documentation, shell history, or Git.

## Security precautions

- Database query values use prepared statements; CSV import fields are not
  concatenated into SQL.
- Customer ticket requests are checked against the booking's customer ID,
  and status is checked before ticket generation or viewing.
- Booking references are validated before they are used as ticket filenames.
- CSV output quotes fields and mitigates spreadsheet formula execution.
- Passwords are not included in this documentation. Generated exports,
  temporary import fixtures, generated tickets, compiled classes, and the
  local secure-runner utility are excluded from Git by the root `.gitignore`.
