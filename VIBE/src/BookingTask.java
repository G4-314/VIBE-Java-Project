public class BookingTask implements Runnable {

    private String bookingName;

    public BookingTask(String bookingName) {
        this.bookingName = bookingName;
    }

    @Override
    public void run() {
        System.out.println(
            bookingName + " is being processed by "
            + Thread.currentThread().getName()
        );
    }
}