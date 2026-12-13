package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Profile;

import java.util.List;
import java.util.function.UnaryOperator;

/** One thing that the player changed in a profile against the built-in one that it began as. */
public final class Change {
    public enum Kind {
        /** One {@link Setting}. */
        SETTING,
        /** Another sky, or other layers. */
        SKY,
        /** An exception that the base has too. */
        EXCEPTION,
        NEW_EXCEPTION,
        /** Exceptions of the base that are gone. */
        REMOVED_EXCEPTIONS,
        /** The same exceptions, where others win. */
        ORDER
    }

    private final Kind kind;
    private final String id;
    private final List<String> path;
    private final Setting<?> setting;
    private final Category category;
    private final int index, count;
    private final String name;
    private final Object value;
    private final UnaryOperator<Profile> reset;

    Change(Kind kind, String id, List<String> path, Setting<?> setting, Category category, int index, int count, String name, Object value,
           UnaryOperator<Profile> reset) {
        this.kind = kind;
        this.id = id;
        this.path = path;
        this.setting = setting;
        this.category = category;
        this.index = index;
        this.count = count;
        this.name = name;
        this.value = value;
        this.reset = reset;
    }

    public Kind kind() { return kind; }

    /** The same for the same thing as long as it is changed. */
    public String id() { return id; }

    /** The page where the player changes it. */
    public List<String> path() { return path; }

    /** For {@link Kind#SETTING}, else null. */
    public Setting<?> setting() { return setting; }

    /** For all kinds about exceptions, else null. */
    public Category category() { return category; }

    /** The place of the exception in the profile, or -1 when it has none. */
    public int index() { return index; }

    /** How many exceptions are gone. */
    public int count() { return count; }

    /** The name of the only exception that it is about, or null. */
    public String name() { return name; }

    /** What it is now. */
    Object value() { return value; }

    /** The profile as if the player had not made this change. */
    public Profile reset(Profile now) { return reset.apply(now); }

    @Override
    public String toString() { return kind + " " + id; }
}
