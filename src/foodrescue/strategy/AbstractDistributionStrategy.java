package foodrescue.strategy;

import foodrescue.model.FoodItem;
import foodrescue.model.Recipient;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Kelas dasar strategi: berisi logika bersama (FEFO, kelayakan, urutan prioritas). */
public abstract class AbstractDistributionStrategy implements DistributionStrategy {

    /** Makanan boleh diberikan bila layak dan penerima punya penyimpanan dingin jika diperlukan. */
    protected boolean isEligible(Recipient r, FoodItem item, LocalDateTime now) {
        return item.isSafeForDistribution(now) && (!item.requiresColdStorage() || r.hasColdStorage());
    }

    protected List<Recipient> sortByPriority(Iterable<Recipient> recipients) {
        List<Recipient> list = new ArrayList<>();
        recipients.forEach(list::add);
        list.sort(Comparator.comparingInt(Recipient::calculatePriority).reversed()
                .thenComparing(Recipient::getId));
        return list;
    }

    /** FEFO: First-Expired-First-Out. */
    protected List<FoodItem> sortByDeadline(List<FoodItem> stock) {
        List<FoodItem> list = new ArrayList<>(stock);
        list.sort(Comparator.comparing(FoodItem::getConsumptionDeadline).thenComparing(FoodItem::getId));
        return list;
    }

    /**
     * Mengalokasikan sampai {@code need} porsi untuk penerima dari stok terurut FEFO.
     * Hasil digabung ke {@code result}; {@code available} dikurangi. Mengembalikan jumlah teralokasi.
     */
    protected int allocateFefo(Recipient r, int need, List<FoodItem> sortedItems,
                               Map<FoodItem, Integer> available, LocalDateTime now, List<Allocation> result) {
        int given = 0;
        for (FoodItem item : sortedItems) {
            if (given >= need) break;
            if (!isEligible(r, item, now)) continue;
            int take = Math.min(need - given, available.getOrDefault(item, 0));
            if (take <= 0) continue;
            available.merge(item, -take, Integer::sum);
            merge(result, r, item, take);
            given += take;
        }
        return given;
    }

    private void merge(List<Allocation> result, Recipient r, FoodItem item, int portions) {
        for (int i = 0; i < result.size(); i++) {
            Allocation a = result.get(i);
            if (a.getRecipient().equals(r) && a.getItem().equals(item)) {
                result.set(i, new Allocation(r, item, a.getPortions() + portions));
                return;
            }
        }
        result.add(new Allocation(r, item, portions));
    }
}
