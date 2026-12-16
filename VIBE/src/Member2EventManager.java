
import java.util.*;

public class Member2EventManager {

    ArrayList<Member2Event> events = new ArrayList<>();

    HashMap<Integer, Member2Event> eventMap = new HashMap<>();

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
}
