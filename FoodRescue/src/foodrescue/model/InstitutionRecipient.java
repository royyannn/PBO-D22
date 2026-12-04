package foodrescue.model;

import foodrescue.exception.InvalidInputException;

/** Penerima berupa lembaga sosial (panti, shelter, dapur umum). */
public class InstitutionRecipient extends Recipient {
    private static final long serialVersionUID = 1L;

    private final InstitutionType institutionType;
    private final int beneficiaries;

    public InstitutionRecipient(String id, String name, String address, int needLevel, boolean coldStorage,
                                InstitutionType institutionType, int beneficiaries) {
        super(id, name, address, needLevel, coldStorage);
        if (institutionType == null) throw new InvalidInputException("Jenis lembaga wajib diisi.");
        if (beneficiaries <= 0) throw new InvalidInputException("Jumlah penerima manfaat harus lebih dari 0.");
        this.institutionType = institutionType;
        this.beneficiaries = beneficiaries;
    }

    @Override
    public int getDailyDemand() { return beneficiaries; }

    @Override
    public int calculatePriority() {
        return getNeedLevel() * 20 + Math.min(beneficiaries, 100) / 2 + institutionType.getPriorityBonus();
    }

    @Override
    public String getTypeLabel() { return institutionType.getLabel(); }

    public InstitutionType getInstitutionType() { return institutionType; }
    public int getBeneficiaries() { return beneficiaries; }
}
