package foodrescue.exception;

/** Dilempar ketika data masukan tidak valid (kosong, negatif, di luar rentang, dll). */
public class InvalidInputException extends FoodRescueException {
    private static final long serialVersionUID = 1L;

    public InvalidInputException(String message) {
        super(message);
    }
}
