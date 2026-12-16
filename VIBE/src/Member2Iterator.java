
import java.util.*;

public class Member2Iterator {

    public static void main(String[] args) {

        ArrayList<String> events = new ArrayList<>();

        events.add("Movie");
        events.add("Concert");
        events.add("Comedy Show");
        events.add("Music Festival");

        // Iterator
        System.out.println("Using Iterator:");

        Iterator<String> itr = events.iterator();

        while (itr.hasNext()) {
            System.out.println(itr.next());
        }

        // ListIterator
        System.out.println("\nUsing ListIterator:");

        ListIterator<String> listItr = events.listIterator();

        while (listItr.hasNext()) {
            System.out.println(listItr.next());
        }

        // Reverse traversal
        System.out.println("\nReverse Order:");

        while (listItr.hasPrevious()) {
            System.out.println(listItr.previous());
        }
    }
}
