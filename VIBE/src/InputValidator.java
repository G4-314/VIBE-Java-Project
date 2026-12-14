import java.util.Scanner;

public class InputValidator {

    public static int readInt(Scanner sc)
            throws InvalidInputException {

        try {
            return Integer.parseInt(sc.nextLine().trim());

        } catch (NumberFormatException e) {
            throw new InvalidInputException(
                    "Invalid input! Please enter a number.");
        }
    }
}