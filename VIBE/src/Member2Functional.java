
import java.util.*;

public class Member2Functional {

    // Functional Interface
    @FunctionalInterface
    interface EventBooking {
        void bookEvent(String eventName);
    }

    // Method for method reference
    public static void displayEvent(String event) {
        System.out.println(event);
    }

    public static void main(String[] args) {

        // Lambda Expression
        EventBooking booking = (eventName) -> {
            System.out.println("Booking confirmed for: " + eventName);
        };

        booking.bookEvent("Concert");

        // ArrayList
        ArrayList<String> events = new ArrayList<>();

        events.add("Movie");
        events.add("Concert");
        events.add("Comedy Show");

        // Lambda Expression
        System.out.println("\nUsing Lambda:");

        events.forEach(event -> System.out.println(event));

        // Method Reference
        System.out.println("\nUsing Method Reference:");

        events.forEach(Member2Functional::displayEvent);
    }
}
