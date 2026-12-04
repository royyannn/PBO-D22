package foodrescue.model;

/** Donatur berupa supermarket (INHERITANCE dari Donor). */
public class Supermarket extends Donor {
    private static final long serialVersionUID = 1L;

    private final String branchName;

    public Supermarket(String id, String name, String address, String contact, String branchName) {
        super(id, name, address, contact);
        this.branchName = requireText(branchName, "Nama cabang");
    }

    public String getBranchName() { return branchName; }

    @Override
    public String getDonorType() { return "Supermarket"; }

    @Override
    public String getDetail() { return "Cabang: " + branchName; }
}
