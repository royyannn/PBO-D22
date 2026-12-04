package foodrescue.test;

import foodrescue.exception.EntityNotFoundException;
import foodrescue.exception.ExpiredFoodException;
import foodrescue.exception.FoodRescueException;
import foodrescue.exception.InsufficientStockException;
import foodrescue.exception.InvalidInputException;
import foodrescue.model.BakeryFood;
import foodrescue.model.CookedFood;
import foodrescue.model.Distribution;
import foodrescue.model.DistributionStatus;
import foodrescue.model.Donation;
import foodrescue.model.FamilyRecipient;
import foodrescue.model.FoodItem;
import foodrescue.model.FreshProduce;
import foodrescue.model.InstitutionRecipient;
import foodrescue.model.InstitutionType;
import foodrescue.model.PackagedFood;
import foodrescue.model.Recipient;
import foodrescue.model.Restaurant;
import foodrescue.model.Supermarket;
import foodrescue.service.AdjustableClock;
import foodrescue.service.DataStore;
import foodrescue.service.FoodRescueService;
import foodrescue.storage.FileStorage;
import foodrescue.strategy.Allocation;
import foodrescue.strategy.FairShareStrategy;
import foodrescue.strategy.UrgencyPriorityStrategy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Runner pengujian sederhana (tanpa library eksternal). Jalankan: java -cp out foodrescue.test.TestRunner */
public class TestRunner {
    private static int passed = 0;
    private static int failed = 0;

    private interface TestCase { void run() throws Exception; }

    private static AdjustableClock clock;
    private static FoodRescueService svc;
    private static Restaurant resto;
    private static Supermarket market;

    private static void setUp() {
        clock = new AdjustableClock(Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), ZoneId.of("UTC")));
        svc = new FoodRescueService(new DataStore(), clock);
        resto = (Restaurant) svc.addDonor(new Restaurant(svc.nextId("DNR"), "RM Sunda", "Jl. A", "0812", "Sunda"));
        market = (Supermarket) svc.addDonor(new Supermarket(svc.nextId("DNR"), "Fresh Mart", "Jl. B", "0813", "Pusat"));
    }

    private static FamilyRecipient family(int need, boolean fridge, int members) {
        return (FamilyRecipient) svc.addRecipient(new FamilyRecipient(svc.nextId("RCP"), "Kel " + svc.nextId("X"),
                "Alamat", need, fridge, members, false, false));
    }

    private static InstitutionRecipient institution(int need, boolean fridge, int n) {
        return (InstitutionRecipient) svc.addRecipient(new InstitutionRecipient(svc.nextId("RCP"), "Panti " + svc.nextId("Y"),
                "Alamat", need, fridge, InstitutionType.ORPHANAGE, n));
    }

    private static CookedFood cooked(int portions, long hours) {
        return new CookedFood(svc.nextId("FD"), "Nasi", portions, svc.now().plusHours(hours), resto);
    }

    private static void donate(FoodItem... items) {
        svc.recordDonation(items[0].getDonor().getId(), List.of(items));
    }

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void expect(Class<? extends FoodRescueException> type, Runnable r) {
        try {
            r.run();
        } catch (FoodRescueException e) {
            if (type.isInstance(e)) return;
            throw new AssertionError("Exception salah: " + e.getClass().getSimpleName());
        }
        throw new AssertionError("Exception " + type.getSimpleName() + " tidak dilempar");
    }

    private static void run(String id, String name, TestCase t) {
        setUp();
        try {
            t.run();
            passed++;
            System.out.printf("[PASS] %s %s%n", id, name);
        } catch (Throwable e) {
            failed++;
            System.out.printf("[FAIL] %s %s -> %s%n", id, name, e.getMessage());
        }
    }

    public static void main(String[] args) {
        run("T01", "Registrasi donatur valid tersimpan", () -> {
            check(svc.getDonors().size() == 2, "jumlah donatur harus 2");
            check(svc.findDonor("DNR001").getDonorType().equals("Restoran"), "tipe donatur salah");
        });

        run("T02", "Nama donatur kosong ditolak (InvalidInputException)", () ->
                expect(InvalidInputException.class, () ->
                        new Restaurant("DNR9", "  ", "Jl. X", "08", "Sunda")));

        run("T03", "Donasi makanan layak berhasil dicatat", () -> {
            Donation d = svc.recordDonation(resto.getId(), List.of(cooked(20, 6)));
            check(d.getTotalPortions() == 20, "total porsi salah");
            check(svc.getAvailableStock().size() == 1, "stok harus 1");
        });

        run("T04", "Donasi mendekati batas konsumsi ditolak (ExpiredFoodException)", () ->
                expect(ExpiredFoodException.class, () -> donate(cooked(10, 1))));

        run("T05", "Donatur/penerima tak dikenal (EntityNotFoundException)", () -> {
            expect(EntityNotFoundException.class, () -> svc.findDonor("XXX"));
            expect(EntityNotFoundException.class, () -> svc.findRecipient("XXX"));
        });

        run("T06", "Polimorfisme: prioritas keluarga vs lembaga dihitung berbeda", () -> {
            Recipient f = family(5, true, 4);
            Recipient i = institution(5, true, 40);
            check(f.calculatePriority() == 5 * 20 + 4 * 2, "prioritas keluarga salah: " + f.calculatePriority());
            check(i.calculatePriority() == 5 * 20 + 20 + 15, "prioritas lembaga salah: " + i.calculatePriority());
            check(i.calculatePriority() > f.calculatePriority(), "lembaga harus lebih tinggi");
        });

        run("T07", "Strategi prioritas memakai FEFO (batas terdekat dulu)", () -> {
            Recipient r = family(5, true, 10);
            CookedFood late = new CookedFood(svc.nextId("FD"), "Nasi Siang", 10, svc.now().plusHours(12), resto);
            CookedFood soon = new CookedFood(svc.nextId("FD"), "Nasi Pagi", 10, svc.now().plusHours(4), resto);
            donate(late);
            donate(soon);
            List<Allocation> plan = svc.createPlan(new UrgencyPriorityStrategy());
            check(plan.size() == 1, "alokasi harus 1");
            check(plan.get(0).getItem().equals(soon), "harus mengambil makanan batas terdekat");
            check(r.getDailyDemand() == 10 && plan.get(0).getPortions() == 10, "porsi harus 10");
        });

        run("T08", "Makanan dingin tidak diberikan ke penerima tanpa kulkas", () -> {
            Recipient noFridge = family(5, false, 4);
            donate(new FreshProduce(svc.nextId("FD"), "Sayur", 10, svc.now().plusDays(2), market));
            check(svc.createPlan(new UrgencyPriorityStrategy()).isEmpty(), "tidak boleh ada alokasi");
            Recipient withFridge = family(3, true, 4);
            List<Allocation> plan = svc.createPlan(new UrgencyPriorityStrategy());
            check(plan.size() == 1 && plan.get(0).getRecipient().equals(withFridge), "harus ke penerima berkulkas");
            check(!noFridge.hasColdStorage(), "sanity check");
        });

        run("T09", "Strategi pemerataan membagi proporsional saat stok kurang", () -> {
            Recipient a = institution(5, true, 30);
            Recipient b = institution(3, true, 10);
            donate(cooked(20, 8));
            List<Allocation> plan = svc.createPlan(new FairShareStrategy());
            int toA = plan.stream().filter(x -> x.getRecipient().equals(a)).mapToInt(Allocation::getPortions).sum();
            int toB = plan.stream().filter(x -> x.getRecipient().equals(b)).mapToInt(Allocation::getPortions).sum();
            check(toA + toB == 20, "seluruh stok harus terbagi");
            check(toA == 15 && toB == 5, "pembagian harus 15:5 tetapi " + toA + ":" + toB);
        });

        run("T10", "Eksekusi rencana mengurangi stok & reserve berlebih ditolak", () -> {
            institution(5, true, 15);
            CookedFood food = cooked(10, 6);
            donate(food);
            svc.executePlan(svc.createPlan(new UrgencyPriorityStrategy()));
            check(food.getRemainingPortions() == 0, "stok harus 0");
            expect(InsufficientStockException.class, () -> food.reserve(1));
        });

        run("T11", "Pembatalan distribusi mengembalikan stok", () -> {
            institution(5, true, 10);
            CookedFood food = cooked(10, 8);
            donate(food);
            Distribution d = svc.executePlan(svc.createPlan(new UrgencyPriorityStrategy())).get(0);
            svc.cancelDistribution(d.getId());
            check(food.getRemainingPortions() == 10, "stok harus kembali 10");
            check(d.getStatus() == DistributionStatus.CANCELLED, "status harus Dibatalkan");
        });

        run("T12", "Makanan kedaluwarsa otomatis dihitung terbuang", () -> {
            CookedFood food = cooked(10, 6);
            donate(food);
            clock.advance(Duration.ofHours(5));
            check(svc.expireOutdatedItems() == 10, "10 porsi harus terbuang");
            check(svc.getAvailableStock().isEmpty(), "stok harus kosong");
            check(svc.generateReport().getWastedPortions() == 10, "laporan terbuang harus 10");
        });

        run("T13", "Kebutuhan harian penerima tidak dilampaui pada perencanaan kedua", () -> {
            institution(5, true, 10);
            donate(cooked(30, 8));
            svc.executePlan(svc.createPlan(new UrgencyPriorityStrategy()));
            check(svc.createPlan(new UrgencyPriorityStrategy()).isEmpty(), "kebutuhan sudah terpenuhi");
        });

        run("T14", "Konfirmasi pengiriman & laporan akhir", () -> {
            institution(5, true, 10);
            donate(cooked(10, 8));
            Distribution d = svc.executePlan(svc.createPlan(new UrgencyPriorityStrategy())).get(0);
            svc.confirmDelivery(d.getId());
            check(svc.generateReport().getDeliveredPortions() == 10, "terkirim harus 10");
            check(svc.generateReport().getRescueRate() == 100.0, "tingkat penyelamatan 100%");
            expect(InvalidInputException.class, () -> svc.confirmDelivery(d.getId()));
        });

        run("T15", "Penyimpanan file: simpan lalu muat kembali", () -> {
            institution(5, true, 10);
            donate(cooked(10, 8), new BakeryFood(svc.nextId("FD"), "Roti", 5, svc.now().plusHours(20), resto));
            Path tmp = Files.createTempFile("foodrescue", ".dat");
            FileStorage fs = new FileStorage(tmp);
            fs.save(svc.getStore());
            DataStore loaded = fs.load();
            FoodRescueService s2 = new FoodRescueService(loaded, clock);
            check(s2.getDonors().size() == 2 && s2.getRecipients().size() == 1, "data master harus sama");
            check(s2.getDonations().size() == 1 && s2.generateReport().getDonatedPortions() == 15, "donasi harus sama");
            Files.deleteIfExists(tmp);
        });

        run("T16", "Makanan kemasan dingin butuh kulkas, kemasan kering tidak", () -> {
            PackagedFood chilled = new PackagedFood("F1", "Yogurt", 5, svc.now().plusDays(3), market, true);
            PackagedFood dry = new PackagedFood("F2", "Biskuit", 5, svc.now().plusDays(3), market, false);
            check(chilled.requiresColdStorage() && !dry.requiresColdStorage(), "aturan dingin salah");
        });

        System.out.printf("%nHasil: %d lulus, %d gagal, total %d skenario.%n", passed, failed, passed + failed);
        if (failed > 0) System.exit(1);
    }
}
