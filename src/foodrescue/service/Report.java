package foodrescue.service;

/** Ringkasan kinerja penyelamatan makanan. */
public class Report {
    private final int donors;
    private final int recipients;
    private final int donatedPortions;
    private final int deliveredPortions;
    private final int plannedPortions;
    private final int wastedPortions;
    private final int remainingPortions;

    public Report(int donors, int recipients, int donatedPortions, int deliveredPortions,
                  int plannedPortions, int wastedPortions, int remainingPortions) {
        this.donors = donors;
        this.recipients = recipients;
        this.donatedPortions = donatedPortions;
        this.deliveredPortions = deliveredPortions;
        this.plannedPortions = plannedPortions;
        this.wastedPortions = wastedPortions;
        this.remainingPortions = remainingPortions;
    }

    public int getDonors() { return donors; }
    public int getRecipients() { return recipients; }
    public int getDonatedPortions() { return donatedPortions; }
    public int getDeliveredPortions() { return deliveredPortions; }
    public int getPlannedPortions() { return plannedPortions; }
    public int getWastedPortions() { return wastedPortions; }
    public int getRemainingPortions() { return remainingPortions; }

    /** Persentase porsi donasi yang berhasil terkirim. */
    public double getRescueRate() {
        return donatedPortions == 0 ? 0 : deliveredPortions * 100.0 / donatedPortions;
    }

    /** Persentase porsi donasi yang terbuang. */
    public double getWasteRate() {
        return donatedPortions == 0 ? 0 : wastedPortions * 100.0 / donatedPortions;
    }

    @Override
    public String toString() {
        return String.format(
                "Donatur terdaftar     : %d%nPenerima terdaftar    : %d%nTotal porsi didonasikan : %d%n"
                        + "Porsi terkirim        : %d%nPorsi direncanakan    : %d%nPorsi masih tersedia  : %d%n"
                        + "Porsi terbuang        : %d%nTingkat penyelamatan  : %.1f%%%nTingkat pemborosan    : %.1f%%",
                donors, recipients, donatedPortions, deliveredPortions, plannedPortions,
                remainingPortions, wastedPortions, getRescueRate(), getWasteRate());
    }
}
