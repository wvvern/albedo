package dev.albedo.core.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class OwnSkies {
    public static final OwnSkies NONE = new OwnSkies(Collections.<SkyDesign>emptyList(), -1);

    private final List<SkyDesign> skies;
    private final int at;

    public OwnSkies(List<SkyDesign> skies, int at) {
        this.skies = Collections.unmodifiableList(new ArrayList<SkyDesign>(skies));
        this.at = at >= 0 && at < skies.size() ? at : -1;
    }

    public List<SkyDesign> skies() { return skies; }

    public int at() { return at; }

    @Override
    public boolean equals(Object o) {
        return o instanceof OwnSkies && ((OwnSkies) o).at == at && ((OwnSkies) o).skies.equals(skies);
    }

    @Override
    public int hashCode() { return Objects.hash(skies, at); }
}
