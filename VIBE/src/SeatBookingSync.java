public class SeatBookingSync {

    private boolean seatBooked = false;

    public synchronized void bookSeat(String customerName) {

        if (!seatBooked) {
            System.out.println(customerName + " booked the seat successfully.");
            seatBooked = true;
        } else {
            System.out.println(customerName + " could not book. Seat already booked.");
        }
    }
}