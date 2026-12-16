public class BookingThread extends Thread {

    private String bookingName;

    public BookingThread(String bookingName) {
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