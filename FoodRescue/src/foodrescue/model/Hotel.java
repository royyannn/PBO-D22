package foodrescue.model;

import foodrescue.exception.InvalidInputException;

/** Donatur berupa hotel (INHERITANCE dari Donor). */
public class Hotel extends Donor {
    private static final long serialVersionUID = 1L;

    private final int stars;

    public Hotel(String id, String name, String address, String contact, int stars) {
        super(id, name, address, contact);
        if (stars < 1 || stars > 5) {
            throw new InvalidInputException("Bintang hotel harus antara 1 sampai 5.");
        }
        this.stars = stars;
    }

    public int getStars() { return stars; }

    @Override
    public String getDonorType() { return "Hotel"; }

    @Override
    public String getDetail() { return "Bintang " + stars; }
}
