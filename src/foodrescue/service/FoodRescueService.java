package foodrescue.service;

import foodrescue.exception.EntityNotFoundException;
import foodrescue.exception.ExpiredFoodException;
import foodrescue.exception.InvalidInputException;
import foodrescue.model.Distribution;
import foodrescue.model.DistributionStatus;
import foodrescue.model.Donation;
import foodrescue.model.Donor;
import foodrescue.model.FoodItem;
import foodrescue.model.Recipient;
import foodrescue.strategy.Allocation;
import foodrescue.strategy.DistributionStrategy;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lapisan logika bisnis aplikasi Food Rescue. */
public class FoodRescueService {
    private final DataStore store;
    private final Clock clock;

    public FoodRescueService(DataStore store, Clock clock) {
        if (store == null || clock == null) throw new InvalidInputException("DataStore dan Clock wajib diisi.");
        this.store = store;
        this.clock = clock;
    }

    public LocalDateTime now() { return LocalDateTime.now(clock); }

    public DataStore getStore() { return store; }

    public String nextId(String prefix) { return store.nextId(prefix); }

    // ---------------------------------------------------------------- Donatur & Penerima

    public Donor addDonor(Donor donor) {
        if (donor == null) throw new InvalidInputException("Donatur tidak boleh null.");
        if (store.donors.containsKey(donor.getId())) throw new InvalidInputException("ID donatur sudah terdaftar.");
        store.donors.put(donor.getId(), donor);
        return donor;
    }

    public Recipient addRecipient(Recipient recipient) {
        if (recipient == null) throw new InvalidInputException("Penerima tidak boleh null.");
        if (store.recipients.containsKey(recipient.getId())) throw new InvalidInputException("ID penerima sudah terdaftar.");
        store.recipients.put(recipient.getId(), recipient);
        return recipient;
    }

    public Donor findDonor(String id) {
        Donor d = store.donors.get(id);
        if (d == null) throw new EntityNotFoundException("Donatur", id);
        return d;
    }

    public Recipient findRecipient(String id) {
        Recipient r = store.recipients.get(id);
        if (r == null) throw new EntityNotFoundException("Penerima", id);
        return r;
    }

    public List<Donor> getDonors() { return new ArrayList<>(store.donors.values()); }

    public List<Recipient> getRecipients() { return new ArrayList<>(store.recipients.values()); }

    // ---------------------------------------------------------------- Donasi

    /** Mencatat donasi. Seluruh item harus masih layak disalurkan saat dicatat. */
    public Donation recordDonation(String donorId, List<FoodItem> items) {
        Donor donor = findDonor(donorId);
        if (items == null || items.isEmpty()) throw new InvalidInputException("Donasi minimal berisi satu item.");
        LocalDateTime now = now();
        for (FoodItem item : items) {
            if (!item.getDonor().equals(donor)) {
                throw new InvalidInputException("Item '" + item.getName() + "' bukan milik donatur tersebut.");
            }
            if (!item.isSafeForDistribution(now)) {
                throw new ExpiredFoodException("'" + item.getName() + "' tidak layak disalurkan: sisa waktu "
                        + item.minutesUntilDeadline(now) + " menit, minimal " + item.getSafetyBufferMinutes() + " menit.");
            }
        }
        Donation donation = new Donation(store.nextId("DON"), donor, now, items);
        store.donations.add(donation);
        return donation;
    }

    public List<Donation> getDonations() { return Collections.unmodifiableList(store.donations); }

    /** Stok makanan yang masih ada dan layak disalurkan, urut batas konsumsi terdekat. */
    public List<FoodItem> getAvailableStock() {
        LocalDateTime now = now();
        List<FoodItem> stock = new ArrayList<>();
        for (Donation d : store.donations) {
            for (FoodItem i : d.getItems()) {
                if (i.getRemainingPortions() > 0 && i.isSafeForDistribution(now)) stock.add(i);
            }
        }
        stock.sort(Comparator.comparing(FoodItem::getConsumptionDeadline));
        return stock;
    }

    /** Menandai sisa stok yang sudah tidak layak sebagai terbuang. Mengembalikan jumlah porsi terbuang baru. */
    public int expireOutdatedItems() {
        LocalDateTime now = now();
        int wasted = 0;
        for (Donation d : store.donations) {
            for (FoodItem i : d.getItems()) {
                if (i.getRemainingPortions() > 0 && !i.isSafeForDistribution(now)) {
                    wasted += i.markRemainingAsWasted();
                }
            }
        }
        return wasted;
    }

    // ---------------------------------------------------------------- Distribusi

    /** Menyusun rencana distribusi (belum mengubah stok). */
    public List<Allocation> createPlan(DistributionStrategy strategy) {
        if (strategy == null) throw new InvalidInputException("Strategi distribusi wajib dipilih.");
        expireOutdatedItems();
        Map<Recipient, Integer> demand = new LinkedHashMap<>();
        for (Recipient r : store.recipients.values()) {
            int remaining = r.getDailyDemand() - receivedToday(r);
            if (remaining > 0) demand.put(r, remaining);
        }
        return strategy.plan(getAvailableStock(), demand, now());
    }

    /** Menjalankan rencana: mengurangi stok dan membuat catatan distribusi berstatus PLANNED. */
    public List<Distribution> executePlan(List<Allocation> plan) {
        List<Distribution> created = new ArrayList<>();
        for (Allocation a : plan) {
            a.getItem().reserve(a.getPortions());
            Distribution dist = new Distribution(store.nextId("DST"), a.getRecipient(), a.getItem(),
                    a.getPortions(), now());
            store.distributions.add(dist);
            created.add(dist);
        }
        return created;
    }

    public Distribution confirmDelivery(String distributionId) {
        Distribution d = findDistribution(distributionId);
        d.markDelivered(now());
        return d;
    }

    /** Membatalkan distribusi dan mengembalikan porsi ke stok bila masih layak; jika tidak, dihitung terbuang. */
    public Distribution cancelDistribution(String distributionId) {
        Distribution d = findDistribution(distributionId);
        d.markCancelled();
        FoodItem item = d.getFoodItem();
        item.restore(d.getPortions());
        if (!item.isSafeForDistribution(now())) item.markRemainingAsWasted();
        return d;
    }

    public Distribution findDistribution(String id) {
        for (Distribution d : store.distributions) {
            if (d.getId().equals(id)) return d;
        }
        throw new EntityNotFoundException("Distribusi", id);
    }

    public List<Distribution> getDistributions() { return Collections.unmodifiableList(store.distributions); }

    /** Total porsi aktif (bukan dibatalkan) yang diterima penerima pada hari ini. */
    public int receivedToday(Recipient r) {
        int total = 0;
        for (Distribution d : store.distributions) {
            if (d.getRecipient().equals(r) && d.getStatus() != DistributionStatus.CANCELLED
                    && d.getPlannedAt().toLocalDate().equals(now().toLocalDate())) {
                total += d.getPortions();
            }
        }
        return total;
    }

    // ---------------------------------------------------------------- Laporan

    public Report generateReport() {
        int donated = 0, wasted = 0, remaining = 0;
        for (Donation d : store.donations) {
            donated += d.getTotalPortions();
            for (FoodItem i : d.getItems()) {
                wasted += i.getWastedPortions();
                remaining += i.getRemainingPortions();
            }
        }
        int delivered = 0, planned = 0;
        for (Distribution d : store.distributions) {
            if (d.getStatus() == DistributionStatus.DELIVERED) delivered += d.getPortions();
            else if (d.getStatus() == DistributionStatus.PLANNED) planned += d.getPortions();
        }
        return new Report(store.donors.size(), store.recipients.size(), donated, delivered, planned, wasted, remaining);
    }
}
