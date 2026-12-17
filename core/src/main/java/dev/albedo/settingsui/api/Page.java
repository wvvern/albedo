// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.PageData;

import java.util.Arrays;
import java.util.List;

public interface Page {
    static Page of(Block... blocks) { return of(Arrays.asList(blocks)); }

    static Page of(List<Block> blocks) { return new PageData(blocks); }

    Page top(Block... blocks);

    Page bottom(Block... blocks);

    Page tab(Text name, String... path);

    Page title(Text name);
}
