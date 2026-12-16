
import java.util.Comparator;

public class Member2Event implements Comparable<Member2Event> {

    private int eventId;
    private String eventName;
    private String category;
    private double price;
    private int availableSeats;

    public Member2Event(int eventId, String eventName,
                        String category, double price,
                        int availableSeats) {

        this.eventId = eventId;
        this.eventName = eventName;
        this.category = category;
        this.price = price;
        this.availableSeats = availableSeats;
    }

    public int getEventId() {
        return eventId;
    }

    public String getEventName() {
        return eventName;
    }

    public String getCategory() {
        return category;
    }

    public double getPrice() {
        return price;
    }

    public int getAvailableSeats() {
        return availableSeats;
    }

    // Comparable: Sort events by name
    @Override
    public int compareTo(Member2Event other) {
        return this.eventName.compareToIgnoreCase(other.eventName);
    }

    // Comparator: Sort events by price
    public static Comparator<Member2Event> priceComparator =
        Comparator.comparingDouble(Member2Event::getPrice);

    // Comparator: Sort events by available seats
    public static Comparator<Member2Event> seatsComparator =
        Comparator.comparingInt(Member2Event::getAvailableSeats);

    @Override
    public String toString() {
        return "ID: " + eventId +
               ", Name: " + eventName +
               ", Category: " + category +
               ", Price: " + price +
               ", Available Seats: " + availableSeats;
    }
}
