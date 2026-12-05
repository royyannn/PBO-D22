# Smart Food Rescue and Distribution System (UAS PBO 2026 - D22)

Aplikasi console berbasis Java 17+ untuk mendistribusikan makanan berlebih dari restoran,
hotel, dan supermarket kepada keluarga/lembaga yang membutuhkan.

## Cara menjalankan
Linux/Mac:  `./run.sh` (Web UI) | `./run.sh console` (CLI) | `./run.sh test` (16 skenario pengujian)
Windows  :  `run.bat`  (Web UI) | `run.bat console`  (CLI) | `run.bat test`

Manual:
    javac -d out $(find src -name "*.java")
    java -cp out foodrescue.ui.WebApp
    java -cp out foodrescue.ui.ConsoleApp
    java -cp out foodrescue.test.TestRunner

Tips demo: pilih menu 13 (Muat data demo) -> 4 (stok) -> 5 (buat distribusi) -> 7 (konfirmasi)
-> 12 (majukan waktu) -> 9 (cek kedaluwarsa) -> 10 (laporan).
Data tersimpan otomatis ke `data/foodrescue.dat`.

## Struktur paket
- model     : Donor (abstract) <- Restaurant/Hotel/Supermarket; FoodItem (abstract) <- CookedFood/BakeryFood/
              PackagedFood/FreshProduce; Recipient (abstract) <- FamilyRecipient/InstitutionRecipient;
              Donation, Distribution, enum
- strategy  : DistributionStrategy (interface) <- AbstractDistributionStrategy <- UrgencyPriorityStrategy/FairShareStrategy
- service   : FoodRescueService (logika bisnis), DataStore (Collection), Report, AdjustableClock
- storage   : FileStorage (serialisasi objek)
- exception : FoodRescueException <- InvalidInput/EntityNotFound/ExpiredFood/InsufficientStock
- ui, test  : ConsoleApp, DemoData, TestRunner

## Penerapan konsep PBO
- Encapsulation : atribut private + setter/validasi (mis. Donor, Recipient.setNeedLevel, FoodItem.reserve)
- Inheritance   : Donor, FoodItem, Recipient, AbstractDistributionStrategy
- Polymorphism  : calculatePriority(), getSafetyBufferMinutes(), requiresColdStorage(), getDonorType(), DistributionStrategy.plan()
- Abstraction   : abstract class Donor/FoodItem/Recipient, interface DistributionStrategy
- Association   : Distribution -> Recipient & FoodItem; Donation -> Donor
- Aggregation   : DataStore mengumpulkan Donor & Recipient
- Composition   : Donation memiliki FoodItem
- Exception     : 4 exception kustom; Collection: List, Map, LinkedHashMap, HashMap

## Aturan bisnis utama
1. Makanan hanya boleh dicatat/disalurkan jika sisa waktu >= safety buffer kategori
   (matang 120 mnt, roti 360, bahan segar 480, kemasan 1440).
2. Makanan dingin (bahan segar / kemasan chilled) hanya untuk penerima yang punya kulkas.
3. Prioritas penerima = tingkat kebutuhan x 20 + faktor jumlah jiwa + bonus (balita/lansia/jenis lembaga).
4. Strategi 1: prioritas + FEFO. Strategi 2: pemerataan proporsional bila stok < total kebutuhan.
5. Kebutuhan harian penerima tidak boleh dilampaui; sisa stok kedaluwarsa dihitung sebagai terbuang.
