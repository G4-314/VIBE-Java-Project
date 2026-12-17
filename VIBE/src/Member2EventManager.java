
import java.util.*;
import java.sql.*;

public class Member2EventManager {

    ArrayList<Member2Event> events = new ArrayList<>();

    HashMap<Integer, Member2Event> eventMap = new HashMap<>();

    public static Member2EventManager loadFromDatabase()
            throws SQLException {

        Member2EventManager manager = new Member2EventManager();

        String query = "SELECT e.event_id, e.event_name, e.category, " +
                "e.ticket_price, " +
                "COUNT(CASE WHEN s.seat_status = 'AVAILABLE' " +
                "THEN 1 END) AS available_seats " +
                "FROM events e LEFT JOIN seats s " +
                "ON e.event_id = s.event_id " +
                "GROUP BY e.event_id, e.event_name, e.category, " +
                "e.ticket_price";

        try (Connection con = DBConnection.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(query)) {

            while (rs.next()) {
                Member2Event event = new Member2Event(
                    rs.getInt("event_id"),
                    rs.getString("event_name"),
                    rs.getString("category"),
                    rs.getDouble("ticket_price"),
                    rs.getInt("available_seats")
                );

                manager.events.add(event);
                manager.eventMap.put(event.getEventId(), event);
            }
        }

        return manager;
    }

    public ArrayList<Member2Event> getEvents() {
        return new ArrayList<>(events);
    }

    // Add event
    public void addEvent(Member2Event event) {
        events.add(event);
        eventMap.put(event.getEventId(), event);
        System.out.println("Event added successfully!");
    }

    // Display all events
    public void displayEvents() {
        if (events.isEmpty()) {
            System.out.println("No events available.");
            return;
        }

        for (Member2Event event : events) {
            System.out.println(event);
        }
    }

    // Search event using ID
    public void searchEvent(int id) {
        Member2Event event = eventMap.get(id);

        if (event != null) {
            System.out.println(event);
        } else {
            System.out.println("Event not found.");
        }
    }

    // Remove event
    public void removeEvent(int id) {
        Member2Event event = eventMap.remove(id);

        if (event != null) {
            events.remove(event);
            System.out.println("Event removed successfully!");
        } else {
            System.out.println("Event not found.");
        }
    }

    // Sort events by name using Comparable
    public void sortByName() {
        Collections.sort(events);
        displayEvents();
    }

    // Sort events by price using Comparator
    public void sortByPrice() {
        events.sort(Member2Event.priceComparator);
        displayEvents();
    }

    // Sort events by available seats using Comparator
    public void sortBySeats() {
        events.sort(Member2Event.seatsComparator);
        displayEvents();
    }
}
