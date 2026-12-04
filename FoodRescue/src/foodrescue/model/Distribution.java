package foodrescue.model;

import foodrescue.exception.InvalidInputException;
import java.io.Serializable;
import java.time.LocalDateTime;

/** Catatan penyaluran sejumlah porsi dari sebuah FoodItem kepada sebuah Recipient. */
public class Distribution implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final Recipient recipient;
    private final FoodItem foodItem;
    private final int portions;
    private final LocalDateTime plannedAt;
    private LocalDateTime deliveredAt;
    private DistributionStatus status = DistributionStatus.PLANNED;

    public Distribution(String id, Recipient recipient, FoodItem foodItem, int portions, LocalDateTime plannedAt) {
        if (recipient == null || foodItem == null) throw new InvalidInputException("Penerima dan makanan wajib diisi.");
        if (portions <= 0) throw new InvalidInputException("Jumlah porsi harus lebih dari 0.");
        this.id = id;
        this.recipient = recipient;
        this.foodItem = foodItem;
        this.portions = portions;
        this.plannedAt = plannedAt;
    }

    public void markDelivered(LocalDateTime when) {
        if (status != DistributionStatus.PLANNED) {
            throw new InvalidInputException("Hanya distribusi berstatus Direncanakan yang dapat dikonfirmasi.");
        }
        status = DistributionStatus.DELIVERED;
        deliveredAt = when;
    }

    public void markCancelled() {
        if (status != DistributionStatus.PLANNED) {
            throw new InvalidInputException("Hanya distribusi berstatus Direncanakan yang dapat dibatalkan.");
        }
        status = DistributionStatus.CANCELLED;
    }

    public String getId() { return id; }
    public Recipient getRecipient() { return recipient; }
    public FoodItem getFoodItem() { return foodItem; }
    public int getPortions() { return portions; }
    public LocalDateTime getPlannedAt() { return plannedAt; }
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public DistributionStatus getStatus() { return status; }

    @Override
    public String toString() {
        return String.format("[%s] %d porsi %s -> %s (%s)", id, portions, foodItem.getName(),
                recipient.getName(), status.getLabel());
    }
}
