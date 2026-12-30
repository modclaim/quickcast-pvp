package com.quickcastpvp.logic;

public enum TriggerMode {
    PRESS("quickcastpvp.trigger_mode.press"),
    HOLD_AND_RELEASE("quickcastpvp.trigger_mode.hold_and_release");

    private final String translationKey;

    TriggerMode(String translationKey) {
        this.translationKey = translationKey;
    }

    public String getTranslationKey() {
        return translationKey;
    }
}
