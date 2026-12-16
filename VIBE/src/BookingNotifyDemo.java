public class BookingNotifyDemo {

    public static void main(String[] args) {

        Object lock = new Object();

        Thread customer = new Thread(() -> {
            synchronized (lock) {
                try {
                    System.out.println("Customer is waiting...");
                    lock.wait();
                    System.out.println("Customer received notification!");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });

        Thread booking = new Thread(() -> {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }

            synchronized (lock) {
                System.out.println("Booking is confirmed.");
                lock.notify();
            }
        });

        customer.start();
        booking.start();
    }
}