package dev.albedo.legacy;

import dev.albedo.core.dev.ChromaTiming;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GLContext;

final class HarnessGpuTimer implements ChromaTiming.GpuTimer {
    private final int query;

    HarnessGpuTimer() {
        query = supported() ? GL15.glGenQueries() : 0;
    }

    static boolean supported() {
        ContextCapabilities caps = GLContext.getCapabilities();
        return caps.OpenGL33 || caps.GL_ARB_timer_query;
    }

    @Override
    public void begin() {
        if (query != 0) GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, query);
    }

    @Override
    public void end() {
        if (query != 0) GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
    }

    @Override
    public long nanos() {
        boolean available = query == 0 || GL15.glGetQueryObjecti(query, GL15.GL_QUERY_RESULT_AVAILABLE) != GL11.GL_FALSE;
        return available ? waitNanos() : -1;
    }

    long waitNanos() {
        return query == 0 ? 0 : GL33.glGetQueryObjecti64(query, GL15.GL_QUERY_RESULT);
    }

    @Override
    public void close() {
        if (query != 0) GL15.glDeleteQueries(query);
    }
}
