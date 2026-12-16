
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class SeatManagement {

    public static void viewSeats(int eventId) {

        String sql = "SELECT * FROM seats WHERE event_id = ? "
                   + "ORDER BY row_label, seat_number";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, eventId);

            try (ResultSet rs = ps.executeQuery()) {

                boolean found = false;

                System.out.println("\n--- SEATS FOR EVENT " + eventId + " ---");
                System.out.println("Seat ID\tSeat\tStatus");

                while (rs.next()) {
                    found = true;

                    Seat seat = new Seat(
                        rs.getInt("seat_id"),
                        rs.getInt("event_id"),
                        rs.getString("row_label"),
                        rs.getInt("seat_number"),
                        rs.getString("seat_status")
                    );

                    System.out.println(
                        seat.getSeatId() + "\t"
                        + seat.getRowLabel() + seat.getSeatNumber() + "\t"
                        + seat.getSeatStatus()
                    );
                }

                if (!found) {
                    System.out.println("No seats found for this event.");
                }
            }

        } catch (SQLException e) {
            System.out.println("Error loading seats: " + e.getMessage());
        }
    }


public static void showSeatLayout(int eventId) {

    String[][] layout = new String[26][100];

int totalRows = 0;
int totalColumns = 0;

    String sql = "SELECT row_label, seat_number, seat_status "
               + "FROM seats WHERE event_id = ? "
               + "ORDER BY row_label, seat_number";

    try (Connection con = DBConnection.getConnection();
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setInt(1, eventId);

        try (ResultSet rs = ps.executeQuery()) {

            boolean found = false;

            while (rs.next()) {
                found = true;

                String row = rs.getString("row_label");
                int number = rs.getInt("seat_number");
                String status = rs.getString("seat_status");

                int rowIndex = row.charAt(0) - 'A';
                int colIndex = number - 1;

                if (rowIndex >= 0 && rowIndex < layout.length &&
    colIndex >= 0 && colIndex < layout[0].length) {

    totalRows = Math.max(totalRows, rowIndex + 1);
    totalColumns = Math.max(totalColumns, colIndex + 1);

                    if (status.equals("AVAILABLE")) {
                        layout[rowIndex][colIndex] = row + number;
                    } else {
                        layout[rowIndex][colIndex] = "XX";
                    }
                }
            }

            if (!found) {
                System.out.println("No seats found.");
                return;
            }

            System.out.println("\n========== SCREEN ==========");
            System.out.println("       EVENT " + eventId);
            System.out.println("----------------------------");

            for (int i = 0; i < totalRows; i++) {
                System.out.print("Row " + (char)('A' + i) + ": ");

                for (int j = 0; j < totalColumns; j++) {

                    if (layout[i][j] == null) {
                        System.out.print("[ -- ] ");
                    } else {
                        System.out.print("[ " + layout[i][j] + " ] ");
                    }
                }

                System.out.println();
            }

            System.out.println("\n[ -- ] = Empty");
            System.out.println("[ XX ] = Booked");
            System.out.println("[ A1 ] = Available");
        }

    } catch (SQLException e) {
        System.out.println("Error displaying seat layout: "
                           + e.getMessage());
    }
}

}
