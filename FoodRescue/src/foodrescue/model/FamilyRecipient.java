package foodrescue.model;

import foodrescue.exception.InvalidInputException;

/** Penerima berupa keluarga prasejahtera. */
public class FamilyRecipient extends Recipient {
    private static final long serialVersionUID = 1L;

    private final int familyMembers;
    private final boolean hasChildUnderFive;
    private final boolean hasElderly;

    public FamilyRecipient(String id, String name, String address, int needLevel, boolean coldStorage,
                           int familyMembers, boolean hasChildUnderFive, boolean hasElderly) {
        super(id, name, address, needLevel, coldStorage);
        if (familyMembers <= 0) throw new InvalidInputException("Jumlah anggota keluarga harus lebih dari 0.");
        this.familyMembers = familyMembers;
        this.hasChildUnderFive = hasChildUnderFive;
        this.hasElderly = hasElderly;
    }

    @Override
    public int getDailyDemand() { return familyMembers; }

    @Override
    public int calculatePriority() {
        int score = getNeedLevel() * 20 + Math.min(familyMembers, 10) * 2;
        if (hasChildUnderFive) score += 10;
        if (hasElderly) score += 5;
        return score;
    }

    @Override
    public String getTypeLabel() { return "Keluarga"; }

    public int getFamilyMembers() { return familyMembers; }
    public boolean hasChildUnderFive() { return hasChildUnderFive; }
    public boolean hasElderly() { return hasElderly; }
}
