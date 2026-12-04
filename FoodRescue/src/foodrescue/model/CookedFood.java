package foodrescue.model;

import java.time.LocalDateTime;

/** Makanan matang: cepat basi, butuh jeda aman 2 jam untuk pengantaran. */
public class CookedFood extends FoodItem {
    private static final long serialVersionUID = 1L;

    public CookedFood(String id, String name, int portions, LocalDateTime deadline, Donor donor) {
        super(id, name, FoodCategory.COOKED, portions, deadline, donor);
    }

    @Override
    public int getSafetyBufferMinutes() { return 120; }

    @Override
    public boolean requiresColdStorage() { return false; }
}
