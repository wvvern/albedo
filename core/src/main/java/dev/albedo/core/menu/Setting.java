package dev.albedo.core.menu;

import dev.albedo.core.config.Profile;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/** One setting of a profile as the player sees it: the page that it is on, its name, and its value, which is never null. */
public final class Setting<T> {
    private final List<String> path;
    private final String id;
    private final String text;
    private final Function<Profile, T> get;
    private final BiFunction<Profile, T, Profile> with;
    private final Predicate<Profile> works;

    /**
     * @param id the only one of this setting in the whole menu
     * @param text the key of the name in the language files
     * @param works whether the setting changes anything in a profile, where the menu leaves out one that does not
     */
    Setting(List<String> path, String id, String text, Function<Profile, T> get, BiFunction<Profile, T, Profile> with, Predicate<Profile> works) {
        this.path = Collections.unmodifiableList(path);
        this.id = id;
        this.text = text;
        this.get = get;
        this.with = with;
        this.works = works;
    }

    static List<String> path(String... words) { return Arrays.asList(words); }

    public List<String> path() { return path; }

    public String id() { return id; }

    public String text() { return text; }

    public T get(Profile p) { return get.apply(p); }

    public Profile with(Profile p, T value) { return with.apply(p, value); }

    public boolean works(Profile p) { return works.test(p); }

    public boolean changed(Profile now, Profile base) { return works(now) && !get(now).equals(get(base)); }

    public Profile reset(Profile now, Profile base) { return with(now, get(base)); }

    @Override
    public String toString() { return id; }
}
