package foodrescue.strategy;

import foodrescue.model.FoodItem;
import foodrescue.model.Recipient;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Antarmuka (ABSTRACTION) strategi penyaluran makanan.
 * Implementasi berbeda memberi hasil berbeda (POLYMORPHISM / Strategy Pattern).
 */
public interface DistributionStrategy {

    String getName();

    String getDescription();

    /**
     * Menyusun rencana alokasi tanpa mengubah stok.
     *
     * @param stock  daftar makanan yang tersedia
     * @param demand sisa kebutuhan porsi tiap penerima
     * @param now    waktu saat perencanaan
     */
    List<Allocation> plan(List<FoodItem> stock, Map<Recipient, Integer> demand, LocalDateTime now);
}
