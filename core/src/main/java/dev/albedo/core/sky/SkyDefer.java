package dev.albedo.core.sky;

public final class SkyDefer<T> {
    private boolean hookRan;
    private boolean hookRanBefore;
    private T waiting;

    public void frameStart() {
        hookRanBefore = hookRan;
        hookRan = false;
        waiting = null;
    }

    public boolean canDefer() {
        return hookRanBefore;
    }

    public boolean defer(T sky) {
        waiting = hookRanBefore ? sky : null;
        return hookRanBefore;
    }

    public T take() {
        hookRan = true;
        T sky = waiting;
        waiting = null;
        return sky;
    }
}
