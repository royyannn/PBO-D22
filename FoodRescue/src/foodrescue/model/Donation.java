package foodrescue.model;

import foodrescue.exception.InvalidInputException;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Satu transaksi donasi dari seorang donatur.
 * COMPOSITION: Donation memiliki daftar FoodItem; item tidak berarti tanpa donasinya.
 * ASSOCIATION: Donation berelasi dengan Donor.
 */
public class Donation implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final Donor donor;
    private final LocalDateTime donatedAt;
    private final List<FoodItem> items;

    public Donation(String id, Donor donor, LocalDateTime donatedAt, List<FoodItem> items) {
        if (donor == null) throw new InvalidInputException("Donatur wajib diisi.");
        if (items == null || items.isEmpty()) throw new InvalidInputException("Donasi minimal berisi satu item makanan.");
        this.id = id;
        this.donor = donor;
        this.donatedAt = donatedAt;
        this.items = new ArrayList<>(items);
    }

    public int getTotalPortions() {
        return items.stream().mapToInt(FoodItem::getTotalPortions).sum();
    }

    public int getRemainingPortions() {
        return items.stream().mapToInt(FoodItem::getRemainingPortions).sum();
    }

    public String getId() { return id; }
    public Donor getDonor() { return donor; }
    public LocalDateTime getDonatedAt() { return donatedAt; }
    public List<FoodItem> getItems() { return Collections.unmodifiableList(items); }

    @Override
    public String toString() {
        return String.format("[%s] %s pada %s - %d item, %d porsi (sisa %d)", id, donor.getName(),
                donatedAt.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")), items.size(), getTotalPortions(), getRemainingPortions());
    }
}
