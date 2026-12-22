package dev.albedo.core.menu;

import dev.albedo.core.config.Config;
import dev.albedo.settingsui.api.Text;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.albedo.core.menu.AlbedoMenu.word;

final class ProfileNames {
    static final String COPY = "-copy";
    // Each "-copy" is one level of the text below.
    private static final int LONGEST_MADE = 256;
    private static final Pattern MADE = Pattern.compile("(.+)-(custom|copy)(?:-([0-9]+))?");

    private ProfileNames() {}

    static Text of(String name) {
        if (Config.isBuiltIn(name)) return Text.of(Texts.builtIn(name));
        if (name.length() > LONGEST_MADE) return Text.data(name);
        Matcher made = MADE.matcher(name);
        if (!made.matches()) return Text.data(name);
        boolean copy = COPY.endsWith(made.group(2));
        if (!copy && !Config.isBuiltIn(made.group(1))) return Text.data(name);
        String key = copy ? "profile.copy" : "profile.mine", number = made.group(3);
        return number == null ? word(key, of(made.group(1))) : word(key + "_more", of(made.group(1)), number);
    }
}
