// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.page;

import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class PageData implements Page {
    public static final class Tab {
        public final Text name;
        public final List<String> path;

        Tab(Text name, List<String> path) {
            this.name = name;
            this.path = path;
        }
    }

    public final List<BlockData> top = new ArrayList<>(), blocks;
    /** Null for a page that scrolls as a whole. */
    public List<BlockData> bottom;
    public final List<Tab> tabs = new ArrayList<>();
    public Text title;
    /** On the first page: a row at the foot of the window, which does not scroll. */
    public RowData foot;

    public PageData(List<Block> blocks) {
        this.blocks = BlockData.of(blocks);
    }

    @Override
    public Page top(Block... more) {
        top.addAll(BlockData.of(Arrays.asList(more)));
        return this;
    }

    @Override
    public Page bottom(Block... more) {
        if (bottom == null) bottom = new ArrayList<>();
        bottom.addAll(BlockData.of(Arrays.asList(more)));
        return this;
    }

    @Override
    public Page tab(Text name, String... path) {
        tabs.add(new Tab(name, Arrays.asList(path)));
        return this;
    }

    @Override
    public Page title(Text name) {
        title = name;
        return this;
    }
}
