
import java.util.*;
import java.util.stream.*;

public class Member2Reports {

    public static void generateReports(List<Member2Event> events) {

        // 1. Total Events
        System.out.println("\n===== EVENT REPORTS =====");

        long total = events.stream().count();

        System.out.println("Total Events: " + total);

        // 2. Category-wise Report
        System.out.println("\nCategory-wise Events:");

        Map<String, Long> categoryReport =
            events.stream()
                  .collect(Collectors.groupingBy(
                      Member2Event::getCategory,
                      Collectors.counting()
                  ));

        categoryReport.forEach((category, count) ->
            System.out.println(category + ": " + count)
        );

        // 3. Average Ticket Price
        double average = events.stream()
            .mapToDouble(Member2Event::getPrice)
            .average()
            .orElse(0);

        System.out.println("\nAverage Ticket Price: " + average);

        // 4. Most Expensive Event
        Optional<Member2Event> expensive =
            events.stream()
                  .max(Comparator.comparingDouble(Member2Event::getPrice));

        System.out.println("\nMost Expensive Event:");

        expensive.ifPresent(System.out::println);
    }

    public static void main(String[] args) {

        ArrayList<Member2Event> events = new ArrayList<>();

        events.add(new Member2Event(1, "Movie", "Entertainment", 200, 50));
        events.add(new Member2Event(2, "Concert", "Music", 500, 30));
        events.add(new Member2Event(3, "Comedy Show", "Comedy", 300, 40));
        events.add(new Member2Event(4, "Music Festival", "Music", 800, 20));

        generateReports(events);
    }
}
