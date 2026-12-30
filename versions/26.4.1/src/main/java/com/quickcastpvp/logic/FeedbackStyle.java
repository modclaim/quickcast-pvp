package com.quickcastpvp.logic;

public enum FeedbackStyle {
    NONE("quickcastpvp.feedback_style.none"),
    ACTION_BAR("quickcastpvp.feedback_style.action_bar"),
    TITLE("quickcastpvp.feedback_style.title"),
    SOUND("quickcastpvp.feedback_style.sound"),
    ALL("quickcastpvp.feedback_style.all");

    private final String translationKey;

    FeedbackStyle(String translationKey) {
        this.translationKey = translationKey;
    }

    public String getTranslationKey() {
        return translationKey;
    }

    public boolean hasActionBar() {
        return this == ACTION_BAR || this == ALL;
    }

    public boolean hasTitle() {
        return this == TITLE;
    }

    public boolean hasSound() {
        return this == SOUND || this == ALL;
    }
}
