package foodrescue.model;

import java.time.LocalDateTime;

/** Makanan kemasan: jeda aman 24 jam, bisa memerlukan penyimpanan dingin (chilled). */
public class PackagedFood extends FoodItem {
    private static final long serialVersionUID = 1L;

    private final boolean chilled;

    public PackagedFood(String id, String name, int portions, LocalDateTime deadline,
                        Donor donor, boolean chilled) {
        super(id, name, FoodCategory.PACKAGED, portions, deadline, donor);
        this.chilled = chilled;
    }

    @Override
    public int getSafetyBufferMinutes() { return 1440; }

    @Override
    public boolean requiresColdStorage() { return chilled; }
}
