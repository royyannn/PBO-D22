package foodrescue.model;

import java.time.LocalDateTime;

/** Roti dan kue: jeda aman 6 jam. */
public class BakeryFood extends FoodItem {
    private static final long serialVersionUID = 1L;

    public BakeryFood(String id, String name, int portions, LocalDateTime deadline, Donor donor) {
        super(id, name, FoodCategory.BAKERY, portions, deadline, donor);
    }

    @Override
    public int getSafetyBufferMinutes() { return 360; }

    @Override
    public boolean requiresColdStorage() { return false; }
}
