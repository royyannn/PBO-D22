package foodrescue.ui;

import foodrescue.model.BakeryFood;
import foodrescue.model.CookedFood;
import foodrescue.model.FreshProduce;
import foodrescue.model.FamilyRecipient;
import foodrescue.model.Hotel;
import foodrescue.model.InstitutionRecipient;
import foodrescue.model.InstitutionType;
import foodrescue.model.PackagedFood;
import foodrescue.model.Restaurant;
import foodrescue.model.Supermarket;
import foodrescue.model.FoodItem;
import foodrescue.service.FoodRescueService;
import java.time.LocalDateTime;
import java.util.List;

/** Data contoh agar aplikasi mudah didemonstrasikan. */
public final class DemoData {
    private DemoData() { }

    public static void load(FoodRescueService s) {
        LocalDateTime now = s.now();

        Restaurant resto = (Restaurant) s.addDonor(new Restaurant(s.nextId("DNR"),
                "RM Sunda Asri", "Jl. HZ Mustofa 12, Tasikmalaya", "0265-111222", "Masakan Sunda"));
        Hotel hotel = (Hotel) s.addDonor(new Hotel(s.nextId("DNR"),
                "Hotel Mutiara", "Jl. Sutisna Senjaya 5, Tasikmalaya", "0265-333444", 4));
        Supermarket market = (Supermarket) s.addDonor(new Supermarket(s.nextId("DNR"),
                "Fresh Mart", "Jl. Ahmad Yani 88, Tasikmalaya", "0265-555666", "Cabang Yani"));

        s.addRecipient(new FamilyRecipient(s.nextId("RCP"), "Keluarga Pak Ujang", "Kp. Cibeureum RT 02",
                4, false, 5, true, false));
        s.addRecipient(new FamilyRecipient(s.nextId("RCP"), "Keluarga Bu Siti", "Kp. Mugarsari RT 05",
                3, true, 3, false, true));
        s.addRecipient(new InstitutionRecipient(s.nextId("RCP"), "Panti Asuhan Harapan", "Jl. Cihideung 21",
                5, true, InstitutionType.ORPHANAGE, 25));
        s.addRecipient(new InstitutionRecipient(s.nextId("RCP"), "Shelter Kasih", "Jl. Siliwangi 9",
                4, false, InstitutionType.SHELTER, 30));
        s.addRecipient(new InstitutionRecipient(s.nextId("RCP"), "Dapur Umum Warga", "Jl. Sukamanah 3",
                3, true, InstitutionType.COMMUNITY_KITCHEN, 40));

        s.recordDonation(resto.getId(), List.<FoodItem>of(
                new CookedFood(s.nextId("FD"), "Nasi Box Ayam", 30, now.plusHours(6), resto)));
        s.recordDonation(hotel.getId(), List.<FoodItem>of(
                new BakeryFood(s.nextId("FD"), "Roti Sobek Buffet", 20, now.plusHours(18), hotel)));
        s.recordDonation(market.getId(), List.<FoodItem>of(
                new PackagedFood(s.nextId("FD"), "Yogurt Cup", 25, now.plusDays(3), market, true),
                new FreshProduce(s.nextId("FD"), "Sayur Bayam & Wortel", 15, now.plusDays(2), market)));
    }
}
