package foodrescue.exception;

/** Kelas dasar semua exception pada aplikasi Food Rescue. */
public class FoodRescueException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public FoodRescueException(String message) {
        super(message);
    }
}
