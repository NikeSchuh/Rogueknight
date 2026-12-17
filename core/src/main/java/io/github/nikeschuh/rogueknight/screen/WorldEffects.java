package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.Disposable;
import java.util.function.Function;

/** An optional render path. Low settings and rejected GL programs never affect room rendering. */
final class WorldEffects implements Disposable {
    private final Function<String, String> fragments;
    private WorldLighting lighting;
    private boolean triedFull;

    WorldEffects(boolean failFogShader) {
        this(path -> failFogShader && path.equals(WorldFog.FRAGMENT)
            ? "not a valid GLSL fragment shader;" : source(path));
    }

    WorldEffects(Function<String, String> fragments) { this.fragments = fragments; }

    WorldLighting forFrame(boolean full) {
        if (!full) {
            dispose();
        } else if (!triedFull) {
            triedFull = true;
            try {
                lighting = new WorldLighting(fragments);
            } catch (RuntimeException unavailable) {
                Gdx.app.error("World effects", "Using the default SpriteBatch shader: " + unavailable.getMessage());
            }
        }
        return lighting;
    }

    @Override public void dispose() {
        var outgoing = lighting;
        lighting = null;
        triedFull = false;
        if (outgoing != null) outgoing.dispose();
    }

    static String source(String path) { return Gdx.files.internal(path).readString(); }

    static ShaderProgram shader(String path, String vertex, String fragment) {
        // LibGDX 1.14.2 loses the native handles of failed shaders/programs. Validate with
        // locally owned handles before creating the managed SpriteBatch-compatible shader.
        var gl = Gdx.gl20;
        int vs = 0, fs = 0, program = 0;
        var status = BufferUtils.newIntBuffer(1);
        try {
            vs = gl.glCreateShader(GL20.GL_VERTEX_SHADER);
            requireHandle(vs, path);
            gl.glShaderSource(vs, prefix(ShaderProgram.prependVertexCode, vertex));
            gl.glCompileShader(vs);
            gl.glGetShaderiv(vs, GL20.GL_COMPILE_STATUS, status);
            if (status.get(0) == 0) throw shaderError(path, gl.glGetShaderInfoLog(vs));

            fs = gl.glCreateShader(GL20.GL_FRAGMENT_SHADER);
            requireHandle(fs, path);
            gl.glShaderSource(fs, prefix(ShaderProgram.prependFragmentCode, fragment));
            gl.glCompileShader(fs);
            gl.glGetShaderiv(fs, GL20.GL_COMPILE_STATUS, status);
            if (status.get(0) == 0) throw shaderError(path, gl.glGetShaderInfoLog(fs));

            program = gl.glCreateProgram();
            requireHandle(program, path);
            gl.glAttachShader(program, vs);
            gl.glAttachShader(program, fs);
            gl.glLinkProgram(program);
            gl.glGetProgramiv(program, GL20.GL_LINK_STATUS, status);
            if (status.get(0) == 0) throw shaderError(path, gl.glGetProgramInfoLog(program));
        } finally {
            if (program != 0) gl.glDeleteProgram(program);
            if (fs != 0) gl.glDeleteShader(fs);
            if (vs != 0) gl.glDeleteShader(vs);
        }
        var managed = new ShaderProgram(vertex, fragment);
        if (managed.isCompiled()) return managed;
        var failure = shaderError(path, managed.getLog());
        disposeAfterFailure(failure, managed);
        throw failure;
    }

    private static String prefix(String header, String source) {
        return header == null ? source : header + source;
    }

    private static void requireHandle(int handle, String path) {
        if (handle == 0) throw shaderError(path, "could not allocate a GL handle");
    }

    private static IllegalStateException shaderError(String path, String log) {
        return new IllegalStateException(path + " could not compile/link: " + log);
    }

    static void disposeAll(Disposable... resources) {
        RuntimeException failure = null;
        for (var resource : resources) {
            if (resource == null) continue;
            try {
                resource.dispose();
            } catch (RuntimeException cleanup) {
                if (failure == null) failure = cleanup;
                else if (failure != cleanup) failure.addSuppressed(cleanup);
            }
        }
        if (failure != null) throw failure;
    }

    static void disposeAfterFailure(Throwable failure, Disposable... resources) {
        try {
            disposeAll(resources);
        } catch (RuntimeException cleanup) {
            if (failure != cleanup) failure.addSuppressed(cleanup);
        }
    }
}
