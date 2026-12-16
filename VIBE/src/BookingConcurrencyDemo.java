
public class BookingConcurrencyDemo {

    public static void main(String[] args) {

        System.out.println("===== THREAD CLASS DEMO =====");

        BookingThread t1 = new BookingThread("Booking 1");
        t1.start();

        System.out.println("\n===== RUNNABLE INTERFACE DEMO =====");

        BookingTask task = new BookingTask("Booking 2");
        Thread t2 = new Thread(task);
        t2.start();

        try {
            t1.join();
            t2.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        System.out.println("\n===== SYNCHRONIZATION DEMO =====");

        SeatBookingSync seat = new SeatBookingSync();

        Thread t3 = new Thread(() -> seat.bookSeat("Customer A"));
        Thread t4 = new Thread(() -> seat.bookSeat("Customer B"));

        t3.start();
        t4.start();

        try {
            t3.join();
            t4.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        System.out.println("\n===== PRODUCER CONSUMER DEMO =====");

        BookingQueue queue = new BookingQueue();

        Thread consumer = new Thread(() -> {
            for (int i = 1; i <= 3; i++) {
                queue.processBooking();
            }
        });

        Thread producer = new Thread(() -> {
            for (int i = 1; i <= 3; i++) {
                queue.addBooking("Booking " + i);
            }
        });

        consumer.start();
        producer.start();

        try {
            consumer.join();
            producer.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        System.out.println("\nAll multithreading demonstrations completed.");
    }
}
