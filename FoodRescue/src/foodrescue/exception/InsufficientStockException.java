package foodrescue.exception;

/** Dilempar ketika porsi yang diminta melebihi stok makanan yang tersedia. */
public class InsufficientStockException extends FoodRescueException {
    private static final long serialVersionUID = 1L;

    public InsufficientStockException(String foodName, int requested, int available) {
        super("Stok '" + foodName + "' tidak cukup. Diminta " + requested
                + " porsi, tersedia " + available + " porsi.");
    }
}
