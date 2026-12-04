package foodrescue.model;

import java.time.LocalDateTime;

/** Bahan segar (sayur/buah): jeda aman 8 jam dan perlu penyimpanan dingin. */
public class FreshProduce extends FoodItem {
    private static final long serialVersionUID = 1L;

    public FreshProduce(String id, String name, int portions, LocalDateTime deadline, Donor donor) {
        super(id, name, FoodCategory.FRESH_PRODUCE, portions, deadline, donor);
    }

    @Override
    public int getSafetyBufferMinutes() { return 480; }

    @Override
    public boolean requiresColdStorage() { return true; }
}
