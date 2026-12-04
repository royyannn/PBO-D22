package foodrescue.ui;

import foodrescue.exception.FoodRescueException;
import foodrescue.model.BakeryFood;
import foodrescue.model.CookedFood;
import foodrescue.model.Distribution;
import foodrescue.model.Donation;
import foodrescue.model.Donor;
import foodrescue.model.FamilyRecipient;
import foodrescue.model.FoodItem;
import foodrescue.model.FreshProduce;
import foodrescue.model.Hotel;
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
import foodrescue.strategy.DistributionStrategy;
import foodrescue.strategy.FairShareStrategy;
import foodrescue.strategy.UrgencyPriorityStrategy;
import java.nio.file.Paths;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/** Antarmuka console (CLI) aplikasi Smart Food Rescue and Distribution System. */
public class ConsoleApp {
    private static final String DATA_FILE = "data/foodrescue.dat";

    private final Scanner in = new Scanner(System.in);
    private final FileStorage storage = new FileStorage(Paths.get(DATA_FILE));
    private final AdjustableClock clock = new AdjustableClock(Clock.systemDefaultZone());
    private final FoodRescueService service;
    private final List<DistributionStrategy> strategies = List.of(new UrgencyPriorityStrategy(), new FairShareStrategy());

    public ConsoleApp() {
        DataStore store;
        try {
            store = storage.load();
        } catch (FoodRescueException e) {
            System.out.println("! " + e.getMessage() + " -> memulai dengan data kosong.");
            store = new DataStore();
        }
        this.service = new FoodRescueService(store, clock);
    }

    public static void main(String[] args) {
        new ConsoleApp().run();
    }

    private void run() {
        System.out.println("=====================================================");
        System.out.println("  SMART FOOD RESCUE AND DISTRIBUTION SYSTEM (D22)");
        System.out.println("=====================================================");
        boolean running = true;
        while (running) {
            printMenu();
            String choice = prompt("Pilih menu");
            try {
                switch (choice) {
                    case "1": addDonor(); break;
                    case "2": addRecipient(); break;
                    case "3": recordDonation(); break;
                    case "4": showStock(); break;
                    case "5": createDistribution(); break;
                    case "6": showDistributions(); break;
                    case "7": confirmDelivery(); break;
                    case "8": cancelDistribution(); break;
                    case "9": checkExpired(); break;
                    case "10": System.out.println("\n" + service.generateReport()); break;
                    case "11": listAll(); break;
                    case "12": advanceTime(); break;
                    case "13": DemoData.load(service); System.out.println("Data demo berhasil dimuat."); break;
                    case "14": storage.save(service.getStore()); System.out.println("Data tersimpan di " + DATA_FILE); break;
                    case "0":
                        storage.save(service.getStore());
                        System.out.println("Data tersimpan. Terima kasih!");
                        running = false;
                        break;
                    default: System.out.println("Menu tidak dikenal.");
                }
            } catch (FoodRescueException e) {
                System.out.println("! Kesalahan: " + e.getMessage());
            }
        }
    }

    private void printMenu() {
        System.out.println("\nWaktu simulasi: " + fmt(service.now()));
        System.out.println(" 1. Daftarkan donatur          8. Batalkan distribusi");
        System.out.println(" 2. Daftarkan penerima         9. Cek makanan kedaluwarsa");
        System.out.println(" 3. Catat donasi makanan      10. Laporan");
        System.out.println(" 4. Lihat stok tersedia       11. Daftar donatur & penerima");
        System.out.println(" 5. Buat distribusi           12. Majukan waktu simulasi");
        System.out.println(" 6. Daftar distribusi         13. Muat data demo");
        System.out.println(" 7. Konfirmasi pengiriman     14. Simpan data     0. Keluar");
    }

    // ------------------------------------------------------------------ menu actions

    private void addDonor() {
        System.out.println("Jenis: 1) Restoran  2) Hotel  3) Supermarket");
        int type = readInt("Pilih jenis", 1, 3);
        String id = service.nextId("DNR");
        String name = prompt("Nama");
        String address = prompt("Alamat");
        String contact = prompt("Kontak");
        Donor donor;
        if (type == 1) donor = new Restaurant(id, name, address, contact, prompt("Jenis masakan"));
        else if (type == 2) donor = new Hotel(id, name, address, contact, readInt("Bintang (1-5)", 1, 5));
        else donor = new Supermarket(id, name, address, contact, prompt("Nama cabang"));
        service.addDonor(donor);
        System.out.println("Berhasil: " + donor);
    }

    private void addRecipient() {
        System.out.println("Jenis: 1) Keluarga  2) Lembaga");
        int type = readInt("Pilih jenis", 1, 2);
        String id = service.nextId("RCP");
        String name = prompt("Nama");
        String address = prompt("Alamat");
        int need = readInt("Tingkat kebutuhan (1-5)", 1, 5);
        boolean fridge = readYesNo("Punya penyimpanan dingin/kulkas");
        Recipient r;
        if (type == 1) {
            int members = readInt("Jumlah anggota keluarga", 1, 50);
            r = new FamilyRecipient(id, name, address, need, fridge, members,
                    readYesNo("Ada balita"), readYesNo("Ada lansia"));
        } else {
            InstitutionType[] types = InstitutionType.values();
            for (int i = 0; i < types.length; i++) System.out.println("  " + (i + 1) + ") " + types[i].getLabel());
            InstitutionType t = types[readInt("Jenis lembaga", 1, types.length) - 1];
            r = new InstitutionRecipient(id, name, address, need, fridge, t,
                    readInt("Jumlah penerima manfaat", 1, 10000));
        }
        service.addRecipient(r);
        System.out.println("Berhasil: " + r);
    }

    private void recordDonation() {
        if (service.getDonors().isEmpty()) {
            System.out.println("Belum ada donatur. Daftarkan donatur terlebih dahulu.");
            return;
        }
        service.getDonors().forEach(d -> System.out.println("  " + d));
        String donorId = prompt("ID donatur");
        Donor donor = service.findDonor(donorId);
        List<FoodItem> items = new ArrayList<>();
        do {
            System.out.println("Kategori: 1) Makanan Matang 2) Roti & Kue 3) Kemasan 4) Bahan Segar");
            int cat = readInt("Pilih kategori", 1, 4);
            String name = prompt("Nama makanan");
            int portions = readInt("Jumlah porsi", 1, 100000);
            int hours = readInt("Batas layak konsumsi (jam dari sekarang)", 1, 24 * 30);
            LocalDateTime deadline = service.now().plusHours(hours);
            String id = service.nextId("FD");
            switch (cat) {
                case 1: items.add(new CookedFood(id, name, portions, deadline, donor)); break;
                case 2: items.add(new BakeryFood(id, name, portions, deadline, donor)); break;
                case 3: items.add(new PackagedFood(id, name, portions, deadline, donor,
                        readYesNo("Perlu disimpan dingin"))); break;
                default: items.add(new FreshProduce(id, name, portions, deadline, donor));
            }
        } while (readYesNo("Tambah item lain"));
        Donation donation = service.recordDonation(donorId, items);
        System.out.println("Donasi tercatat: " + donation);
    }

    private void showStock() {
        List<FoodItem> stock = service.getAvailableStock();
        if (stock.isEmpty()) {
            System.out.println("Tidak ada stok layak salur.");
            return;
        }
        System.out.println("\nStok layak salur (urut batas konsumsi terdekat):");
        for (FoodItem i : stock) {
            System.out.printf("  %s | urgensi: %s | sisa waktu: %d menit%n", i, i.getUrgencyLabel(service.now()),
                    i.minutesUntilDeadline(service.now()));
        }
    }

    private void createDistribution() {
        for (int i = 0; i < strategies.size(); i++) {
            System.out.printf(" %d) %s - %s%n", i + 1, strategies.get(i).getName(), strategies.get(i).getDescription());
        }
        DistributionStrategy strategy = strategies.get(readInt("Pilih strategi", 1, strategies.size()) - 1);
        List<Allocation> plan = service.createPlan(strategy);
        if (plan.isEmpty()) {
            System.out.println("Tidak ada alokasi yang dapat dibuat (stok habis / kebutuhan terpenuhi / tidak cocok).");
            return;
        }
        System.out.println("\nRencana distribusi (" + strategy.getName() + "):");
        plan.forEach(a -> System.out.println("  - " + a));
        if (readYesNo("Jalankan rencana ini")) {
            List<Distribution> created = service.executePlan(plan);
            System.out.println(created.size() + " distribusi dibuat. Gunakan menu 7 untuk konfirmasi pengiriman.");
        }
    }

    private void showDistributions() {
        if (service.getDistributions().isEmpty()) System.out.println("Belum ada distribusi.");
        service.getDistributions().forEach(d -> System.out.println("  " + d));
    }

    private void confirmDelivery() {
        showDistributions();
        System.out.println("Berhasil: " + service.confirmDelivery(prompt("ID distribusi")));
    }

    private void cancelDistribution() {
        showDistributions();
        System.out.println("Dibatalkan: " + service.cancelDistribution(prompt("ID distribusi")));
    }

    private void checkExpired() {
        int wasted = service.expireOutdatedItems();
        System.out.println(wasted == 0 ? "Tidak ada makanan baru yang kedaluwarsa."
                : wasted + " porsi ditandai sebagai terbuang karena tidak layak lagi.");
    }

    private void listAll() {
        System.out.println("\nDonatur:");
        service.getDonors().forEach(d -> System.out.println("  " + d));
        System.out.println("Penerima:");
        service.getRecipients().forEach(r -> System.out.println("  " + r));
        System.out.println("Donasi:");
        service.getDonations().forEach(d -> System.out.println("  " + d));
    }

    private void advanceTime() {
        int hours = readInt("Majukan waktu simulasi (jam)", 1, 24 * 30);
        clock.advance(Duration.ofHours(hours));
        System.out.println("Waktu simulasi sekarang: " + fmt(service.now()));
    }

    // ------------------------------------------------------------------ helpers

    private String prompt(String label) {
        System.out.print(label + ": ");
        return in.hasNextLine() ? in.nextLine().trim() : "0";
    }

    private int readInt(String label, int min, int max) {
        while (true) {
            String s = prompt(label);
            try {
                int v = Integer.parseInt(s);
                if (v >= min && v <= max) return v;
                System.out.println("  Masukkan angka " + min + " - " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("  Input harus berupa angka.");
            }
        }
    }

    private boolean readYesNo(String label) {
        while (true) {
            String s = prompt(label + " (y/n)").toLowerCase();
            if (s.equals("y") || s.equals("ya")) return true;
            if (s.equals("n") || s.equals("t") || s.equals("tidak")) return false;
            System.out.println("  Jawab y atau n.");
        }
    }

    private static String fmt(LocalDateTime t) {
        return t.toString().replace('T', ' ').substring(0, 16);
    }
}
