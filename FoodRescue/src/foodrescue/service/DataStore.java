package foodrescue.service;

import foodrescue.model.Distribution;
import foodrescue.model.Donation;
import foodrescue.model.Donor;
import foodrescue.model.Recipient;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Wadah seluruh data aplikasi (COLLECTION: Map dan List).
 * AGGREGATION: DataStore mengumpulkan Donor/Recipient yang dapat berdiri sendiri.
 */
public class DataStore implements Serializable {
    private static final long serialVersionUID = 1L;

    final Map<String, Donor> donors = new LinkedHashMap<>();
    final Map<String, Recipient> recipients = new LinkedHashMap<>();
    final List<Donation> donations = new ArrayList<>();
    final List<Distribution> distributions = new ArrayList<>();
    private final Map<String, Integer> counters = new HashMap<>();

    String nextId(String prefix) {
        int n = counters.merge(prefix, 1, Integer::sum);
        return String.format("%s%03d", prefix, n);
    }
}
