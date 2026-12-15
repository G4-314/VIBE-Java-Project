import java.util.LinkedList;
import java.util.Queue;

public class BookingQueue {

    private Queue<String> bookings = new LinkedList<>();

    public synchronized void addBooking(String booking) {

        bookings.add(booking);

        System.out.println("Booking request added: " + booking);

        notifyAll();
    }

    public synchronized String processBooking() {

        while (bookings.isEmpty()) {

            try {
                System.out.println("No bookings available. Waiting...");
                wait();

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }

        String booking = bookings.poll();

        System.out.println("Processing booking: " + booking);

        return booking;
    }
}