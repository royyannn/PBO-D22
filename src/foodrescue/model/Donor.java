package foodrescue.model;

import foodrescue.exception.InvalidInputException;
import java.io.Serializable;
import java.util.Objects;

/**
 * Abstraksi donatur makanan (restoran, hotel, supermarket).
 * Menerapkan ABSTRACTION (kelas abstrak) dan ENCAPSULATION (atribut private + validasi).
 */
public abstract class Donor implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private String name;
    private String address;
    private String contact;

    protected Donor(String id, String name, String address, String contact) {
        this.id = requireText(id, "ID donatur");
        setName(name);
        setAddress(address);
        setContact(contact);
    }

    protected static String requireText(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidInputException(field + " tidak boleh kosong.");
        }
        return value.trim();
    }

    /** Jenis donatur, diimplementasikan berbeda oleh tiap subclass (POLYMORPHISM). */
    public abstract String getDonorType();

    /** Detail khusus tiap jenis donatur. */
    public abstract String getDetail();

    public String getId() { return id; }
    public String getName() { return name; }
    public String getAddress() { return address; }
    public String getContact() { return contact; }

    public void setName(String name) { this.name = requireText(name, "Nama donatur"); }
    public void setAddress(String address) { this.address = requireText(address, "Alamat donatur"); }
    public void setContact(String contact) { this.contact = requireText(contact, "Kontak donatur"); }

    @Override
    public boolean equals(Object o) {
        return o instanceof Donor && ((Donor) o).id.equals(id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("[%s] %s (%s) - %s", id, name, getDonorType(), getDetail());
    }
}
