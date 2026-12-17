
import java.util.*;
import java.util.stream.*;

public class Member2StreamAPI {

    public static void filterByMaximumPrice(
            ArrayList<Member2Event> events, double maximumPrice) {

        if (events.isEmpty()) {
            System.out.println("No events available.");
            return;
        }

        long count = events.stream()
            .filter(event -> event.getPrice() <= maximumPrice)
            .count();

        System.out.println("\nEvents with ticket price up to Rs. "
            + maximumPrice + ":");

        events.stream()
            .filter(event -> event.getPrice() <= maximumPrice)
            .map(Member2Event::getEventName)
            .forEach(System.out::println);

        System.out.println("Matching Events: " + count);
    }

    public static void main(String[] args) {

        ArrayList<Member2Event> events = new ArrayList<>();

        events.add(new Member2Event(1, "Movie", "Entertainment", 200, 50));
        events.add(new Member2Event(2, "Concert", "Music", 500, 30));
        events.add(new Member2Event(3, "Comedy Show", "Comedy", 300, 40));
        events.add(new Member2Event(4, "Music Festival", "Music", 800, 20));

        // 1. Filter - Events with price below 500
        System.out.println("Events below Rs. 500:");

        events.stream()
              .filter(e -> e.getPrice() < 500)
              .forEach(System.out::println);

        // 2. Map - Display only event names
        System.out.println("\nEvent Names:");

        events.stream()
              .map(Member2Event::getEventName)
              .forEach(System.out::println);

        // 3. Sorted - Sort events by price
        System.out.println("\nEvents sorted by price:");

        events.stream()
              .sorted(Comparator.comparingDouble(Member2Event::getPrice))
              .forEach(System.out::println);

        // 4. Collect - Store filtered events in a list
        List<Member2Event> affordableEvents =
              events.stream()
                    .filter(e -> e.getPrice() < 500)
                    .collect(Collectors.toList());

        System.out.println("\nAffordable Events:");
        affordableEvents.forEach(System.out::println);

        // 5. Count - Total number of events
        long total = events.stream().count();

        System.out.println("\nTotal Events: " + total);
    }
}
