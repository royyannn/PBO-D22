package foodrescue.strategy;

import foodrescue.model.FoodItem;
import foodrescue.model.Recipient;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Strategi pemerataan: bila stok kurang dari total kebutuhan, setiap penerima mendapat porsi
 * proporsional terhadap kebutuhannya. Sisa pembulatan dibagikan satu per satu menurut prioritas.
 */
public class FairShareStrategy extends AbstractDistributionStrategy {

    @Override
    public String getName() { return "Pemerataan Proporsional"; }

    @Override
    public String getDescription() {
        return "Stok dibagi proporsional terhadap kebutuhan seluruh penerima agar semua mendapat bagian.";
    }

    @Override
    public List<Allocation> plan(List<FoodItem> stock, Map<Recipient, Integer> demand, LocalDateTime now) {
        List<Allocation> result = new ArrayList<>();
        List<FoodItem> items = sortByDeadline(stock);
        Map<FoodItem, Integer> available = new HashMap<>();
        int totalStock = 0;
        for (FoodItem i : items) {
            if (i.isSafeForDistribution(now)) {
                available.put(i, i.getRemainingPortions());
                totalStock += i.getRemainingPortions();
            }
        }
        long totalDemand = demand.values().stream().mapToLong(Integer::longValue).sum();
        if (totalDemand == 0 || totalStock == 0) return result;

        List<Recipient> order = sortByPriority(demand.keySet());
        Map<Recipient, Integer> received = new LinkedHashMap<>();

        // Tahap 1: jatah proporsional (dibulatkan ke bawah)
        for (Recipient r : order) {
            int need = demand.get(r);
            int share = totalStock >= totalDemand ? need : (int) ((long) need * totalStock / totalDemand);
            received.put(r, allocateFefo(r, share, items, available, now, result));
        }

        // Tahap 2: sisa stok dibagikan satu per satu menurut prioritas
        boolean progress = true;
        while (progress) {
            progress = false;
            for (Recipient r : order) {
                if (received.get(r) < demand.get(r)
                        && allocateFefo(r, 1, items, available, now, result) > 0) {
                    received.merge(r, 1, Integer::sum);
                    progress = true;
                }
            }
        }
        return result;
    }
}
