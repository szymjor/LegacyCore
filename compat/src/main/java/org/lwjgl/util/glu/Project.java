package org.lwjgl.util.glu;

import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** GLU perspective multiplication with the legacy matrix semantics. */
public final class Project {
    // One scratch buffer per calling thread; no allocation in steady-state rendering.
    private static final ThreadLocal<FloatBuffer> PROJECTION = ThreadLocal.withInitial(() -> {
        FloatBuffer buffer = BufferUtils.createFloatBuffer(16);
        buffer.put(11, -1.0f);
        return buffer;
    });

    private Project() {}

    public static void gluPerspective(float fovy, float aspect, float zNear, float zFar) {
        float halfAngle = (fovy / 2.0f) * (float)Math.PI / 180.0f;
        float sine = (float)Math.sin(halfAngle);
        float depth = zFar - zNear;
        // The legacy GLU multiplication skips only these degenerate inputs.
        // glFrustum has stricter near/far requirements and is not equivalent.
        if (depth == 0.0f || sine == 0.0f || aspect == 0.0f) return;
        float cotangent = (float)Math.cos(halfAngle) / sine;
        FloatBuffer matrix = PROJECTION.get();
        matrix.put(0, cotangent / aspect);
        matrix.put(5, cotangent);
        matrix.put(10, -(zFar + zNear) / depth);
        matrix.put(14, -2.0f * zNear * zFar / depth);
        GL11.glMultMatrixf(matrix);
    }
}
