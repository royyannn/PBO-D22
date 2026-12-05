package foodrescue.model;

import foodrescue.exception.InsufficientStockException;
import foodrescue.exception.InvalidInputException;
import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Abstraksi item makanan yang didonasikan.
 * Setiap kategori makanan punya aturan kelayakan berbeda (POLYMORPHISM).
 */
public abstract class FoodItem implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String name;
    private final FoodCategory category;
    private final int totalPortions;
    private final LocalDateTime consumptionDeadline;
    private final Donor donor;

    private int remainingPortions;
    private int wastedPortions;

    protected FoodItem(String id, String name, FoodCategory category, int totalPortions,
                       LocalDateTime consumptionDeadline, Donor donor) {
        if (id == null || id.trim().isEmpty()) throw new InvalidInputException("ID makanan tidak boleh kosong.");
        if (name == null || name.trim().isEmpty()) throw new InvalidInputException("Nama makanan tidak boleh kosong.");
        if (totalPortions <= 0) throw new InvalidInputException("Jumlah porsi harus lebih dari 0.");
        if (consumptionDeadline == null) throw new InvalidInputException("Batas kelayakan konsumsi wajib diisi.");
        if (donor == null) throw new InvalidInputException("Donatur wajib diisi.");
        this.id = id;
        this.name = name.trim();
        this.category = category;
        this.totalPortions = totalPortions;
        this.remainingPortions = totalPortions;
        this.consumptionDeadline = consumptionDeadline;
        this.donor = donor;
    }

    /** Jeda minimum (menit) sebelum batas konsumsi agar makanan masih aman disalurkan. */
    public abstract int getSafetyBufferMinutes();

    /** Apakah makanan memerlukan penyimpanan dingin di sisi penerima. */
    public abstract boolean requiresColdStorage();

    public long minutesUntilDeadline(LocalDateTime now) {
        return Duration.between(now, consumptionDeadline).toMinutes();
    }

    /** Makanan layak disalurkan bila sisa waktu >= safety buffer. */
    public boolean isSafeForDistribution(LocalDateTime now) {
        return minutesUntilDeadline(now) >= getSafetyBufferMinutes();
    }

    public boolean isExpired(LocalDateTime now) {
        return minutesUntilDeadline(now) <= 0;
    }

    /** Tingkat urgensi penyaluran berdasarkan sisa waktu efektif. */
    public String getUrgencyLabel(LocalDateTime now) {
        long effective = minutesUntilDeadline(now) - getSafetyBufferMinutes();
        if (effective < 0) return "TIDAK LAYAK";
        if (effective <= 180) return "KRITIS";
        if (effective <= 720) return "SEDANG";
        return "RENDAH";
    }

    /** Mengambil porsi dari stok. */
    public void reserve(int portions) {
        if (portions <= 0) throw new InvalidInputException("Jumlah porsi harus lebih dari 0.");
        if (portions > remainingPortions) {
            throw new InsufficientStockException(name, portions, remainingPortions);
        }
        remainingPortions -= portions;
    }

    /** Mengembalikan porsi ke stok (misalnya saat distribusi dibatalkan). */
    public void restore(int portions) {
        if (portions <= 0) throw new InvalidInputException("Jumlah porsi harus lebih dari 0.");
        if (remainingPortions + portions > totalPortions - wastedPortions) {
            throw new InvalidInputException("Pengembalian porsi melebihi jumlah awal.");
        }
        remainingPortions += portions;
    }

    /** Menandai seluruh sisa porsi sebagai terbuang. Mengembalikan jumlah porsi terbuang. */
    public int markRemainingAsWasted() {
        int w = remainingPortions;
        wastedPortions += w;
        remainingPortions = 0;
        return w;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public FoodCategory getCategory() { return category; }
    public int getTotalPortions() { return totalPortions; }
    public int getRemainingPortions() { return remainingPortions; }
    public int getWastedPortions() { return wastedPortions; }
    public LocalDateTime getConsumptionDeadline() { return consumptionDeadline; }
    public Donor getDonor() { return donor; }

    @Override
    public boolean equals(Object o) {
        return o instanceof FoodItem && ((FoodItem) o).id.equals(id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("[%s] %s (%s) sisa %d/%d porsi, batas %s, dari %s",
                id, name, category.getLabel(), remainingPortions, totalPortions,
                consumptionDeadline.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")), donor.getName());
    }
}
