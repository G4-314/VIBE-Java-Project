import java.util.Scanner;
import java.sql.Connection;
import java.sql.SQLException;
public class App {
   
    public static void main(String[] args) {

    Scanner sc = new Scanner(System.in);
    int choice;

    EventManagement event = new EventManagement(sc);
    Reports reports = new Reports();

    System.out.print("Enter MySQL password: ");
    DBConnection.setPassword(sc.nextLine());
    try (Connection con = DBConnection.getConnection()) {
    System.out.println("Database connected successfully!");
} catch (SQLException e) {
    System.out.println("Database connection failed!");
    sc.close();
    return;
}

    do {
        System.out.println("\n========== VIBE EVENT BOOKING SYSTEM ==========");
        System.out.println("1. Admin Login");
        System.out.println("2. Customer Management");
        System.out.println("3. Event Management");
        System.out.println("4. Seat & Booking Management");
        System.out.println("5. Payment Management");
        System.out.println("6. Reports");
        System.out.println("7. Exit");
        System.out.println("8. File Management");
        System.out.print("Enter your choice: ");

        try {
    choice = InputValidator.readInt(sc);
} catch (InvalidInputException e) {
    System.out.println(e.getMessage());
    choice = 0;
    continue;
}
        switch (choice) {

            case 1:
                Admin admin = authenticateAdmin(sc);

                if (admin != null) {
                    System.out.println("Login successful!");
                   User user = admin;
                   user.showWelcome();
                    AdminManagement.showMenu(sc, admin);
                } else {
                    System.out.println("Login failed or database unavailable.");
                }
                break;

            case 2:
                CustomerManagement.showMenu(sc);
                break;

            case 3:
                int eventChoice;

                do {
                    System.out.println("\n========== EVENT MANAGEMENT ==========");
                    System.out.println("1. Add Event");
                    System.out.println("2. View Events");
                    System.out.println("3. Search Event");
                    System.out.println("4. Deactivate Event");
                    System.out.println("5. Back to Main Menu");
                    System.out.println("6. Collections-based Event Operations");
                    System.out.print("Enter your choice: ");

                    try {
                        eventChoice = Integer.parseInt(sc.nextLine());
                    } catch (NumberFormatException e) {
                        eventChoice = 0;
                    }

                    switch (eventChoice) {

                        case 1:
    if (authenticateAdmin(sc) != null) {
        event.addEvent();
    } else {
        System.out.println("Access denied. Admin login required.");
    }
    break;

                        case 2:
                            event.viewEvents();
                            break;

                        case 3:
                            event.searchEvent();
                            break;

                        case 4:
    if (authenticateAdmin(sc) != null) {
        event.deleteEvent();
    } else {
        System.out.println("Access denied. Admin login required.");
    }
    break;

                        case 5:
                            System.out.println("Returning to main menu...");
                            break;

                        case 6:
                            showCollectionsEventOperations(sc);
                            break;

                        default:
                            System.out.println("Invalid choice!");
                    }

                } while (eventChoice != 5);
                break;

            case 4:
                BookingMenu.showMenu(sc);
                break;

            case 5:
                PaymentManagement.showMenu(sc);
                break;

            case 6:
    if (authenticateAdmin(sc) == null) {
        System.out.println("Access denied. Admin login required.");
        break;
    }

    int reportChoice;

                do {
                    System.out.println("\n========== REPORTS ==========");
                    System.out.println("1. Total Events Report");
                    System.out.println("2. Event Seat Report");
                    System.out.println("3. Category Report");
                    System.out.println("4. Back to Main Menu");
                    System.out.println("5. Collections and Stream API Report");
                    System.out.print("Enter your choice: ");

                    try {
                        reportChoice = Integer.parseInt(sc.nextLine());
                    } catch (NumberFormatException e) {
                        reportChoice = 0;
                    }

                    switch (reportChoice) {

                        case 1:
                            reports.totalEvents();
                            break;

                        case 2:
                            reports.eventSeatReport();
                            break;

                        case 3:
                            reports.categoryReport();
                            break;

                        case 4:
                            System.out.println("Returning to main menu...");
                            break;

                        case 5:
                            reports.collectionsReport();
                            break;

                        default:
                            System.out.println("Invalid choice!");
                    }

                } while (reportChoice != 4);
                break;

            case 7:
                System.out.println("Thank you for using VIBE!");
                break;

            case 8:
                FileManagementMenu.showAuthenticatedMenu(sc);
                break;

            default:
                System.out.println("Invalid choice. Try again.");
        }

    } while (choice != 7);

    sc.close();
}
private static void showCollectionsEventOperations(Scanner sc) {

    Member2EventManager manager;

    try {
        manager = Member2EventManager.loadFromDatabase();
    } catch (SQLException e) {
        System.out.println("Unable to load events: " + e.getMessage());
        return;
    }

    int collectionChoice;

    do {
        System.out.println("\n========== COLLECTIONS EVENT OPERATIONS ==========");
        System.out.println("1. Display all events");
        System.out.println("2. Search event by ID");
        System.out.println("3. Sort events by name");
        System.out.println("4. Sort events by ticket price");
        System.out.println("5. Sort events by available seats");
        System.out.println("6. Back to Event Management");
        System.out.println("7. Forward traversal using Iterator");
        System.out.println("8. Reverse traversal using ListIterator");
        System.out.println("9. Display events using Lambda and Method Reference");
        System.out.println("10. Filter events using Stream API");
        System.out.print("Enter your choice: ");

        try {
            collectionChoice = Integer.parseInt(sc.nextLine());
        } catch (NumberFormatException e) {
            collectionChoice = 0;
        }

        switch (collectionChoice) {

            case 1:
                manager.displayEvents();
                break;

            case 2:
                System.out.print("Enter event ID: ");

                try {
                    int eventId = Integer.parseInt(sc.nextLine());
                    manager.searchEvent(eventId);
                } catch (NumberFormatException e) {
                    System.out.println("Invalid event ID!");
                }
                break;

            case 3:
                manager.sortByName();
                break;

            case 4:
                manager.sortByPrice();
                break;

            case 5:
                manager.sortBySeats();
                break;

            case 6:
                System.out.println("Returning to Event Management...");
                break;

            case 7:
                Member2Iterator.displayForward(manager.getEvents());
                break;

            case 8:
                Member2Iterator.displayReverse(manager.getEvents());
                break;

            case 9:
                Member2Functional.displayEvents(manager.getEvents());
                break;

            case 10:
                System.out.print("Enter maximum ticket price: ");

                try {
                    double maximumPrice =
                        Double.parseDouble(sc.nextLine());

                    if (maximumPrice < 0) {
                        System.out.println(
                            "Maximum ticket price cannot be negative!");
                    } else {
                        Member2StreamAPI.filterByMaximumPrice(
                            manager.getEvents(), maximumPrice);
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Invalid maximum ticket price!");
                }
                break;

            default:
                System.out.println("Invalid choice!");
        }

    } while (collectionChoice != 6);
}
private static Admin authenticateAdmin(Scanner sc) {

    System.out.print("Enter admin username: ");
    String username = sc.nextLine();

    System.out.print("Enter admin password: ");
    String password = sc.nextLine();

    return AdminLogin.login(username, password);
}
    

}