package foodrescue.model;

/** Jenis lembaga penerima bantuan beserta bobot prioritas dasarnya. */
public enum InstitutionType {
    ORPHANAGE("Panti Asuhan", 15),
    SHELTER("Shelter / Penampungan", 12),
    NURSING_HOME("Panti Jompo", 12),
    COMMUNITY_KITCHEN("Dapur Umum", 8);

    private final String label;
    private final int priorityBonus;

    InstitutionType(String label, int priorityBonus) {
        this.label = label;
        this.priorityBonus = priorityBonus;
    }

    public String getLabel() {
        return label;
    }

    public int getPriorityBonus() {
        return priorityBonus;
    }
}
