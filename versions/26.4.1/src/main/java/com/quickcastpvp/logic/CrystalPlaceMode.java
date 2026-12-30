package com.quickcastpvp.logic;

public enum CrystalPlaceMode {
    TRY_PLACE("quickcastpvp.crystal_mode.try_place"),
    PLACE_AT_CROSSHAIR_IF_POSSIBLE("quickcastpvp.crystal_mode.place_at_crosshair_if_possible");

    private final String translationKey;

    CrystalPlaceMode(String translationKey) {
        this.translationKey = translationKey;
    }

    public String getTranslationKey() {
        return translationKey;
    }
}
