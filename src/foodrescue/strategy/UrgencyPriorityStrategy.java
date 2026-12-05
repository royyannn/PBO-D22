package foodrescue.strategy;

import foodrescue.model.FoodItem;
import foodrescue.model.Recipient;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Strategi prioritas: penerima dengan skor prioritas tertinggi dilayani dahulu hingga
 * kebutuhannya terpenuhi, memakai makanan yang paling cepat kedaluwarsa (FEFO).
 */
public class UrgencyPriorityStrategy extends AbstractDistributionStrategy {

    @Override
    public String getName() { return "Prioritas Penerima + FEFO"; }

    @Override
    public String getDescription() {
        return "Penerima berprioritas tinggi dipenuhi dulu; makanan yang paling cepat kedaluwarsa dipakai lebih awal.";
    }

    @Override
    public List<Allocation> plan(List<FoodItem> stock, Map<Recipient, Integer> demand, LocalDateTime now) {
        List<Allocation> result = new ArrayList<>();
        List<FoodItem> items = sortByDeadline(stock);
        Map<FoodItem, Integer> available = new HashMap<>();
        for (FoodItem i : items) available.put(i, i.getRemainingPortions());

        for (Recipient r : sortByPriority(demand.keySet())) {
            allocateFefo(r, demand.get(r), items, available, now, result);
        }
        return result;
    }
}
