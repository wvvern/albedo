package dev.albedo.core.dev;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

final class TeamPaints {
    static final double TINTED = 0.95;

    private static final class Paint {
        final Teams.Part part;
        final Appearance look;
        final int[] argb;

        Paint(Teams.Part part, Appearance look, int[] argb) {
            this.part = part;
            this.look = look;
            this.argb = argb;
        }
    }

    private final Map<TeamColor, Map<String, Paint>> paints = new TreeMap<TeamColor, Map<String, Paint>>();

    void painted(TeamColor team, Teams.Part part, String texture, Appearance look, int[] argb) {
        paints.computeIfAbsent(team, t -> new TreeMap<String, Paint>()).put(texture, new Paint(part, look, argb));
    }

    List<String> check(TeamColor team, Appearance look, int rgb) {
        List<String> lines = new ArrayList<String>();
        for (Teams.Part part : new Teams.Part[]{Teams.Part.SKIN, Teams.Part.ARMOR}) {
            int before = lines.size();
            for (Map.Entry<String, Paint> e : paints.getOrDefault(team, new TreeMap<String, Paint>()).entrySet()) {
                Paint paint = e.getValue();
                if (paint.part == part && paint.look.equals(look)) lines.add(line(team, part, e.getKey(), HarnessImages.tinted(paint.argb, rgb)));
            }
            if (lines.size() == before) lines.add(HarnessLog.FAIL_PREFIX + "teamtint " + team.key() + ": no " + part.key() + " was painted");
        }
        return lines;
    }

    private static String line(TeamColor team, Teams.Part part, String texture, double tinted) {
        String line = String.format(Locale.ROOT, "teamtint %s: %.0f %% of the %s %s is in the team color",
                team.key(), tinted * 100, part.key(), texture);
        if (tinted >= TINTED) return line;
        return String.format(Locale.ROOT, "%s%s, expected at least %.0f %%", HarnessLog.FAIL_PREFIX, line, TINTED * 100);
    }
}
