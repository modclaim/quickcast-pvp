package com.quickcastpvp.logic;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import java.util.function.Supplier;

public enum QuickCastAction {
    PEARL(
            "pearl",
            "quickcastpvp.action.pearl",
            "quickcastpvp.feedback.success.pearl",
            "quickcastpvp.feedback.miss.pearl",
            () -> Items.ENDER_PEARL
    ),
    WIND_CHARGE(
            "wind_charge",
            "quickcastpvp.action.wind_charge",
            "quickcastpvp.feedback.success.wind_charge",
            "quickcastpvp.feedback.miss.wind_charge",
            () -> Items.WIND_CHARGE
    ),
    END_CRYSTAL(
            "end_crystal",
            "quickcastpvp.action.end_crystal",
            "quickcastpvp.feedback.success.end_crystal",
            "quickcastpvp.feedback.miss.end_crystal",
            () -> Items.END_CRYSTAL
    );

    private final String id;
    private final String displayNameKey;
    private final String successMessageKey;
    private final String notFoundMessageKey;
    private final Supplier<Item> itemSupplier;

    QuickCastAction(
            String id,
            String displayNameKey,
            String successMessageKey,
            String notFoundMessageKey,
            Supplier<Item> itemSupplier
    ) {
        this.id = id;
        this.displayNameKey = displayNameKey;
        this.successMessageKey = successMessageKey;
        this.notFoundMessageKey = notFoundMessageKey;
        this.itemSupplier = itemSupplier;
    }

    public String getId() {
        return id;
    }

    public String getDisplayNameKey() {
        return displayNameKey;
    }

    public String getSuccessMessageKey() {
        return successMessageKey;
    }

    public String getNotFoundMessageKey() {
        return notFoundMessageKey;
    }

    public Item getItem() {
        return itemSupplier.get();
    }
}
