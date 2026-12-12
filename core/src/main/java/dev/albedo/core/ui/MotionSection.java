package dev.albedo.core.ui;

import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyTurning;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** The Motion section of the sky list: a heading that opens the Turning slider and the options of a sky that turns. */
final class MotionSection {
    private static final String ID = "sky.motion";
    /** The labels of the options under Turning, which show only while the sky turns. */
    private static final String[] TURNING_OPTIONS = {Labels.TURNING_SPEED, Labels.TURNING_FOLLOW, Labels.POLE_HEIGHT,
        Labels.DIRECTION, Labels.POLE, Labels.TRAILS, Labels.TRAIL_LIGHT};

    private final Ui ui;
    private final Section section;

    /** @param relayout tells the screen that the layout changed, so that it draws the frame again */
    MotionSection(Ui ui, Runnable relayout) {
        this.ui = ui;
        this.section = new Section(ui, ID, relayout);
    }

    /**
     * The heading, and under it when it is open the Turning slider with its options indented under it while the sky turns,
     * one item for each row, so that a short window scrolls to each.
     */
    List<Column.Item> items(SkyDesign design, Consumer<SkyDesign> set) {
        int row = SkyLayersEditor.ROW;
        SkyTurning t = design.turning();
        boolean open = section.isOpen();
        int labelW = Math.max(ui.width(Labels.TURNING) + Form.INDENT, ui.widest(Arrays.asList(TURNING_OPTIONS)) + 2 * Form.INDENT) + 8;
        List<Column.Item> items = new ArrayList<Column.Item>();
        items.add(Column.of(Ui.H + (open ? 2 : Ui.GAP), (x, y, w) ->
                section.header(x, y, w, "Motion", Labels.turning(t), (open ? "Hide" : "Show") + " the turning of the sky")));
        if (!open) return items;
        List<TurningRow> options = t.turns() ? options(design, set) : Collections.<TurningRow>emptyList();
        for (int i = 0; i <= options.size(); i++) {
            int index = i;
            items.add(Column.of(i == options.size() ? row + Ui.GAP : row, (x, y, w) -> {
                Form form = new Form(ui, x, w, labelW), turning = form.indented();
                form.guide(y, row);
                if (index > 0) {
                    turning.guide(y, row);
                    options.get(index - 1).draw(turning.indented(), y);
                    return false;
                }
                int amount = turning.slider("sky.turning", y, Labels.TURNING, Labels.TURNING_TIP, t.amount());
                if (amount == t.amount()) return false;
                set.accept(design.withTurning(t.withAmount(amount)));
                return (amount > 0) != t.turns(); // the options show or hide under it
            }));
        }
        return items;
    }

    private interface TurningRow {
        void draw(Form form, int y);
    }

    /** The rows of the options of a sky that turns, indented under the Turning slider. */
    private List<TurningRow> options(SkyDesign design, Consumer<SkyDesign> set) {
        SkyTurning t = design.turning();
        Consumer<SkyTurning> put = next -> set.accept(design.withTurning(next));
        List<TurningRow> rows = new ArrayList<TurningRow>();
        rows.add((options, y) -> {
            int speed = options.range("sky.turning.speed", y, Labels.TURNING_SPEED, Labels.TURNING_SPEED_TIP, t.speed(), 1,
                    SkyTurning.MAX_SPEED, "x");
            if (speed != t.speed()) put.accept(t.withSpeed(speed));
        });
        rows.add((options, y) -> {
            boolean follow = t.clock() == SkyTurning.Clock.WORLD;
            if (options.toggle("sky.turning.follow", y, Labels.TURNING_FOLLOW, Labels.TURNING_FOLLOW_TIP, follow) != follow) {
                put.accept(t.withClock(follow ? SkyTurning.Clock.REAL : SkyTurning.Clock.WORLD));
            }
        });
        rows.add((options, y) -> {
            int height = options.range("sky.turning.height", y, Labels.POLE_HEIGHT, Labels.POLE_HEIGHT_TIP, t.poleHeight(), 0,
                    SkyTurning.MAX_POLE_HEIGHT, "");
            if (height != t.poleHeight()) put.accept(t.withPoleHeight(height));
        });
        rows.add((options, y) -> {
            options.label(y, Ui.H, Labels.DIRECTION, null);
            SkyTurning.Direction d = ui.choice("sky.turning.direction", options.lx(), y, options.cw(), SkyTurning.Direction.values(),
                    t.direction(), Labels::direction, Labels::directionTip);
            if (d != t.direction()) put.accept(t.withDirection(d));
        });
        rows.add((options, y) -> {
            int pole = options.range("sky.turning.pole", y, Labels.POLE, Labels.POLE_TIP, t.pole(), 0, SkyTurning.MAX_POLE, "");
            if (pole != t.pole()) put.accept(t.withPole(pole));
        });
        rows.add((options, y) -> {
            int trails = options.range("sky.turning.trails", y, Labels.TRAILS, Labels.TRAILS_TIP, t.trails(), 0, SkyTurning.MAX_TRAILS,
                    "");
            if (trails != t.trails()) put.accept(t.withTrails(trails));
        });
        rows.add((options, y) -> {
            int light = options.slider("sky.turning.light", y, Labels.TRAIL_LIGHT, Labels.TRAIL_LIGHT_TIP, t.trailLight());
            if (light != t.trailLight()) put.accept(t.withTrailLight(light));
        });
        return rows;
    }
}
