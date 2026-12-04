package foodrescue.model;

/** Donatur berupa restoran (INHERITANCE dari Donor). */
public class Restaurant extends Donor {
    private static final long serialVersionUID = 1L;

    private final String cuisineType;

    public Restaurant(String id, String name, String address, String contact, String cuisineType) {
        super(id, name, address, contact);
        this.cuisineType = requireText(cuisineType, "Jenis masakan");
    }

    public String getCuisineType() { return cuisineType; }

    @Override
    public String getDonorType() { return "Restoran"; }

    @Override
    public String getDetail() { return "Masakan: " + cuisineType; }
}
