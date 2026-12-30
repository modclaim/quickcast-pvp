package com.quickcastpvp.logic;

public enum AfterUseBehavior {
    RESTORE("quickcastpvp.after_use.restore"),
    KEEP_NEW_SLOT("quickcastpvp.after_use.keep_new_slot");

    private final String translationKey;

    AfterUseBehavior(String translationKey) {
        this.translationKey = translationKey;
    }

    public String getTranslationKey() {
        return translationKey;
    }
}
