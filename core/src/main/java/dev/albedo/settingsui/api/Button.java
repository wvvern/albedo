// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

public final class Button implements Control {
    private final Text name;
    private final Runnable action;
    private final Supplier<Popup> popup;
    private final Icon icon;
    private final boolean main, small, red, chosen, gap;

    private Button(Text name, Runnable action, Supplier<Popup> popup, Icon icon, boolean main, boolean small, boolean red, boolean chosen,
        boolean gap) {
        this.name = name;
        this.action = action;
        this.popup = popup;
        this.icon = icon;
        this.main = main;
        this.small = small;
        this.red = red;
        this.chosen = chosen;
        this.gap = gap;
    }

    public static Button of(Text name, Runnable action) {
        return new Button(name, action, null, null, false, false, false, false, false);
    }

    public static Button opens(Text name, Supplier<Popup> popup) {
        return new Button(name, null, popup, null, false, false, false, false, false);
    }

    public static Button more(Button... entries) {
        List<Button> all = Collections.unmodifiableList(new ArrayList<>(Arrays.asList(entries)));
        return opens(Text.of("albedo.ui.more"), () -> Popup.menu(all)).small(Icon.MORE);
    }

    public Button icon(Icon before) { return new Button(name, action, popup, before, main, false, red, chosen, gap); }

    public Button small(Icon alone) { return new Button(name, action, popup, alone, main, true, red, chosen, gap); }

    public Button main() { return new Button(name, action, popup, icon, true, small, red, chosen, gap); }

    public Button red() { return new Button(name, action, popup, icon, main, small, true, chosen, gap); }

    public Button chosen(boolean now) { return new Button(name, action, popup, icon, main, small, red, now, gap); }

    public Button gap() { return new Button(name, action, popup, icon, main, small, red, chosen, true); }

    public Text name() { return name; }

    public Runnable action() { return action; }

    public Supplier<Popup> popup() { return popup; }

    public Icon icon() { return icon; }

    public boolean isOff() { return action == null && popup == null; }

    public boolean isMain() { return main; }

    public boolean isSmall() { return small; }

    public boolean isRed() { return red; }

    public boolean isChosen() { return chosen; }

    public boolean hasGap() { return gap; }
}
