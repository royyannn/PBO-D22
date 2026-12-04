package foodrescue.exception;

/** Dilempar ketika donatur, penerima, donasi, atau distribusi tidak ditemukan. */
public class EntityNotFoundException extends FoodRescueException {
    private static final long serialVersionUID = 1L;

    public EntityNotFoundException(String entity, String id) {
        super(entity + " dengan ID '" + id + "' tidak ditemukan.");
    }
}
