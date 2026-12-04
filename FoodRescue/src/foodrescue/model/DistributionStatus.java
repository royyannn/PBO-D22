package foodrescue.model;

/** Status siklus hidup sebuah distribusi. */
public enum DistributionStatus {
    PLANNED("Direncanakan"),
    DELIVERED("Terkirim"),
    CANCELLED("Dibatalkan");

    private final String label;

    DistributionStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
