package dev.albedo.core.sky;

public final class SkyGpuBake {
    private enum State { IDLE, UNSUPPORTED, BAKING, READY, FAILED }

    public static final class Step {
        public enum Kind { NONE, RELEASE, BAKE }

        public static final Step NONE = new Step(Kind.NONE, null, 0, 0);
        public static final Step RELEASE = new Step(Kind.RELEASE, null, 0, 0);

        public final Kind kind;
        public final SkyBakePlan plan;
        public final int startTile;
        public final int endTile;
        public final boolean first;
        public final boolean last;

        private Step(Kind kind, SkyBakePlan plan, int startTile, int endTile) {
            this.kind = kind;
            this.plan = plan;
            this.startTile = startTile;
            this.endTile = endTile;
            this.first = plan != null && startTile == 0;
            this.last = plan != null && endTile >= plan.tileCount();
        }

        public int firstVertex() { return startTile * SkyBakePlan.TILE_VERTICES; }

        public int vertexCount() { return (endTile - startTile) * SkyBakePlan.TILE_VERTICES; }

        static Step bake(SkyBakePlan plan, int startTile, int endTile) {
            return new Step(Kind.BAKE, plan, startTile, endTile);
        }
    }

    private State state = State.IDLE;
    private long targetSerial = -1;
    private SkyBakePlan plan;
    private int nextTile;

    public Step sync(SkyImage img, int maxTextureSize) {
        if (img == null || !img.drawsFast8k()) return release(State.IDLE);
        SkyBakePlan nextPlan = SkyBakePlan.forLimit(img.width(), maxTextureSize);
        if (nextPlan == null) return release(State.UNSUPPORTED);
        if (img.bakedSerial() != targetSerial || !nextPlan.equals(plan)) {
            state = State.BAKING;
            targetSerial = img.bakedSerial();
            plan = nextPlan;
            nextTile = 0;
        }
        if (state != State.BAKING) return Step.NONE;
        return Step.bake(plan, nextTile, Math.min(plan.tileCount(), nextTile + plan.tilesPerFrame()));
    }

    public boolean releaseIfInactive(SkyImage img) {
        return (img == null || !img.drawsFast8k()) && release(State.IDLE) == Step.RELEASE;
    }

    public void advance(int completedEnd) {
        if (state != State.BAKING) return;
        nextTile = completedEnd;
        if (nextTile >= plan.tileCount()) state = State.READY;
    }

    public void fail() {
        if (state == State.IDLE || state == State.UNSUPPORTED) return;
        state = State.FAILED;
        nextTile = 0;
    }

    public boolean readyFor(SkyImage img) {
        return state == State.READY && img != null && img.drawsFast8k() && img.bakedSerial() == targetSerial;
    }

    public boolean pendingFor(SkyImage img) {
        if (img == null || !img.drawsFast8k() || state == State.UNSUPPORTED) return false;
        return !((state == State.READY || state == State.FAILED) && img.bakedSerial() == targetSerial);
    }

    private Step release(State next) {
        boolean hadTarget = state != State.IDLE && state != State.UNSUPPORTED;
        state = next;
        targetSerial = -1;
        plan = null;
        nextTile = 0;
        return hadTarget ? Step.RELEASE : Step.NONE;
    }
}
