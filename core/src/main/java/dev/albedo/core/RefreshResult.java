package dev.albedo.core;

public final class RefreshResult {
    public enum Outcome {
        UNCHANGED,
        REPAINTED,
        REBUILT_CHUNKS,
        RELOADED
    }

    public final Outcome outcome;
    public final int repainted;
    public final long millis;
    public final String reason;

    private RefreshResult(Outcome outcome, int repainted, long millis, String reason) {
        this.outcome = outcome;
        this.repainted = repainted;
        this.millis = millis;
        this.reason = reason;
    }

    static final RefreshResult NOTHING = painted(0, false, 0);

    static RefreshResult painted(int repainted, boolean rebuiltChunks, long millis) {
        Outcome o = rebuiltChunks ? Outcome.REBUILT_CHUNKS : repainted > 0 ? Outcome.REPAINTED : Outcome.UNCHANGED;
        return new RefreshResult(o, repainted, millis, null);
    }

    static RefreshResult reloaded(String reason) {
        return new RefreshResult(Outcome.RELOADED, 0, 0, reason);
    }

    String describe() {
        switch (outcome) {
            case UNCHANGED: return null;
            case RELOADED: return "Resources reload because " + reason;
            default:
                return "Repainted " + repainted + " textures" + (outcome == Outcome.REBUILT_CHUNKS ? " and rebuilt chunks" : "")
                        + " in " + millis + " ms";
        }
    }

    @Override
    public String toString() {
        return outcome + (reason != null ? " (" + reason + ")" : " " + repainted);
    }
}
