// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.page;

import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class PageData implements Page {
    public static final class Tab {
        public final Text name;
        public final List<String> path;
        public final boolean aside;

        Tab(Text name, List<String> path, boolean aside) {
            this.name = name;
            this.path = path;
            this.aside = aside;
        }
    }

    public final List<BlockData> top = new ArrayList<>(), blocks;
    public List<BlockData> bottom;
    public final List<Tab> tabs = new ArrayList<>();
    public Button tabAction;
    public Text title;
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
        tabs.add(new Tab(name, Collections.unmodifiableList(Arrays.asList(path.clone())), false));
        return this;
    }

    @Override
    public Page sideTab(Text name, String... path) {
        tabs.add(new Tab(name, Collections.unmodifiableList(Arrays.asList(path.clone())), true));
        return this;
    }

    @Override
    public Page tabAction(Button action) {
        tabAction = action;
        return this;
    }

    @Override
    public Page title(Text name) {
        title = name;
        return this;
    }
}
