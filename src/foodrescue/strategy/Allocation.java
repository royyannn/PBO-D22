package foodrescue.strategy;

import foodrescue.model.FoodItem;
import foodrescue.model.Recipient;

/** Hasil rencana alokasi: sekian porsi dari makanan tertentu untuk penerima tertentu. */
public class Allocation {
    private final Recipient recipient;
    private final FoodItem item;
    private final int portions;

    public Allocation(Recipient recipient, FoodItem item, int portions) {
        this.recipient = recipient;
        this.item = item;
        this.portions = portions;
    }

    public Recipient getRecipient() { return recipient; }
    public FoodItem getItem() { return item; }
    public int getPortions() { return portions; }

    @Override
    public String toString() {
        return String.format("%d porsi %s -> %s", portions, item.getName(), recipient.getName());
    }
}
