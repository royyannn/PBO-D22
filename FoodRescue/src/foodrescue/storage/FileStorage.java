package foodrescue.storage;

import foodrescue.exception.FoodRescueException;
import foodrescue.service.DataStore;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Penyimpanan data permanen berbasis file (serialisasi objek Java). */
public class FileStorage {
    private final Path path;

    public FileStorage(Path path) {
        this.path = path;
    }

    public void save(DataStore store) {
        try {
            if (path.getParent() != null) Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path);
                 ObjectOutputStream oos = new ObjectOutputStream(out)) {
                oos.writeObject(store);
            }
        } catch (IOException e) {
            throw new FoodRescueException("Gagal menyimpan data: " + e.getMessage());
        }
    }

    public boolean exists() {
        return Files.exists(path);
    }

    public DataStore load() {
        if (!exists()) return new DataStore();
        try (InputStream in = Files.newInputStream(path);
             ObjectInputStream ois = new ObjectInputStream(in)) {
            return (DataStore) ois.readObject();
        } catch (IOException | ClassNotFoundException e) {
            throw new FoodRescueException("Gagal memuat data: " + e.getMessage());
        }
    }
}
