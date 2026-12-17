package dev.albedo.core.shader;

public enum ShaderState {
    NOT_STARTED,
    RUNNING,
    READY,
    FAILED,
    CLOSED;

    public ShaderState to(ShaderState next) {
        return allows(next) ? next : this;
    }

    public boolean usable() {
        return this == READY;
    }

    public boolean dead() {
        return this == FAILED || this == CLOSED;
    }

    private boolean allows(ShaderState next) {
        if (next == CLOSED) return true;
        switch (this) {
            case NOT_STARTED:
                return next == RUNNING || next == READY || next == FAILED;
            case RUNNING:
                return next == READY || next == FAILED;
            case READY:
                // A precompiled pipeline goes to the game again in each frame.
                return next == READY || next == FAILED;
            default:
                return false;
        }
    }
}
