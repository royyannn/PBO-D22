package foodrescue.model;

/** Kategori makanan yang didonasikan. */
public enum FoodCategory {
    COOKED("Makanan Matang"),
    BAKERY("Roti & Kue"),
    PACKAGED("Makanan Kemasan"),
    FRESH_PRODUCE("Bahan Segar");

    private final String label;

    FoodCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
