package com.cobbleworks.bloodmoon.event;

import java.util.Optional;

/** The rare scenes. At most one of them happens in a night. */
public enum RareEvent {
    COVEN("coven", "Blood Coven", "Three voices hold a shield. Silence them in time."),
    FIELD("field", "Silent Field", "Watch the crows, not the hats."),
    HUNT("hunt", "Wild Hunt", "The pack wants one of you. A roof ends the hunt.");

    private final String key;
    private final String title;
    private final String hint;

    RareEvent(String key, String title, String hint) {
        this.key = key;
        this.title = title;
        this.hint = hint;
    }

    public String key() { return key; }
    public String title() { return title; }
    public String hint() { return hint; }

    public static Optional<RareEvent> byKey(String key) {
        for (RareEvent event : values()) {
            if (event.key.equalsIgnoreCase(key)) {
                return Optional.of(event);
            }
        }
        return Optional.empty();
    }
}
