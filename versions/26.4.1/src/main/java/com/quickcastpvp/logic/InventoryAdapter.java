package com.quickcastpvp.logic;

public interface InventoryAdapter {
    /**
     * Gets the currently selected hotbar slot (0..8).
     */
    int getSelectedSlot();

    /**
     * Sets the currently selected hotbar slot (0..8).
     */
    void setSelectedSlot(int slot);

    /**
     * Checks if the item at the specified slot matches the target action item and has count > 0.
     */
    boolean isItemInSlot(int slot, QuickCastAction action);

    /**
     * Returns the item count of the matching action item in the given slot, or 0 if none.
     */
    default int getItemCountInSlot(int slot, QuickCastAction action) {
        return isItemInSlot(slot, action) ? 1 : 0;
    }
}
