package foodrescue.exception;

/** Dilempar ketika makanan sudah melewati / terlalu dekat dengan batas kelayakan konsumsi. */
public class ExpiredFoodException extends FoodRescueException {
    private static final long serialVersionUID = 1L;

    public ExpiredFoodException(String message) {
        super(message);
    }
}
