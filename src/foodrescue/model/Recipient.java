package foodrescue.model;

import foodrescue.exception.InvalidInputException;
import java.io.Serializable;
import java.util.Objects;

/** Abstraksi penerima bantuan makanan (keluarga atau lembaga). */
public abstract class Recipient implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private String name;
    private String address;
    private int needLevel;          // 1 (rendah) .. 5 (sangat mendesak)
    private boolean coldStorage;    // memiliki kulkas / penyimpanan dingin

    protected Recipient(String id, String name, String address, int needLevel, boolean coldStorage) {
        if (id == null || id.trim().isEmpty()) throw new InvalidInputException("ID penerima tidak boleh kosong.");
        this.id = id;
        setName(name);
        setAddress(address);
        setNeedLevel(needLevel);
        this.coldStorage = coldStorage;
    }

    /** Kebutuhan porsi per hari (berbeda tiap jenis penerima). */
    public abstract int getDailyDemand();

    /** Skor prioritas penyaluran; makin tinggi makin diutamakan (POLYMORPHISM). */
    public abstract int calculatePriority();

    public abstract String getTypeLabel();

    public String getId() { return id; }
    public String getName() { return name; }
    public String getAddress() { return address; }
    public int getNeedLevel() { return needLevel; }
    public boolean hasColdStorage() { return coldStorage; }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) throw new InvalidInputException("Nama penerima tidak boleh kosong.");
        this.name = name.trim();
    }

    public void setAddress(String address) {
        if (address == null || address.trim().isEmpty()) throw new InvalidInputException("Alamat penerima tidak boleh kosong.");
        this.address = address.trim();
    }

    public void setNeedLevel(int needLevel) {
        if (needLevel < 1 || needLevel > 5) throw new InvalidInputException("Tingkat kebutuhan harus 1 sampai 5.");
        this.needLevel = needLevel;
    }

    public void setColdStorage(boolean coldStorage) { this.coldStorage = coldStorage; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Recipient && ((Recipient) o).id.equals(id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("[%s] %s (%s) kebutuhan %d porsi/hari, level %d, prioritas %d, kulkas: %s",
                id, name, getTypeLabel(), getDailyDemand(), needLevel, calculatePriority(),
                coldStorage ? "ya" : "tidak");
    }
}
