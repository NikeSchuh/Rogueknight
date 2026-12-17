package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ScreenUtils;

import io.github.nikeschuh.rogueknight.world.PointLight;

/** Additive illumination in world-pixel space, sampled only by the world composite. */
final class WorldLighting implements Disposable {
    private final FrameBuffer buffer = new FrameBuffer(Pixmap.Format.RGBA8888,
        WorldViewport.WIDTH, WorldViewport.HEIGHT, false);
    private final Texture falloff = createFalloff();
    private final ShaderProgram shader = createShader();
    private final Color previous = new Color();
    private Texture sampled;

    void render(SpriteBatch batch, Iterable<PointLight> lights) {
        int src = batch.getBlendSrcFunc(), dst = batch.getBlendDstFunc();
        int srcAlpha = batch.getBlendSrcFuncAlpha(), dstAlpha = batch.getBlendDstFuncAlpha();
        previous.set(batch.getColor());
        boolean blending = batch.isBlendingEnabled();
        buffer.begin();
        try {
            ScreenUtils.clear(0, 0, 0, 0);
            batch.enableBlending();
            batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE);
            batch.begin();
            try {
                for (PointLight light : lights) {
                    float strength = light.intensity();
                    batch.setColor(light.red() * strength, light.green() * strength, light.blue() * strength, 1);
                    float radius = light.radius();
                    batch.draw(falloff, light.x() - radius, light.y() - radius, radius * 2, radius * 2);
                }
            } finally {
                batch.end();
            }
        } finally {
            batch.setColor(previous);
            batch.setBlendFunctionSeparate(src, dst, srcAlpha, dstAlpha);
            if (!blending) batch.disableBlending();
            buffer.end();
        }
    }

    ShaderProgram shader() { return shader; }

    /** Called with the composite shader active and unit zero reserved for the world. */
    void bindForComposite() {
        Texture texture = buffer.getColorBufferTexture();
        if (sampled != texture) {
            texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            sampled = texture;
        }
        texture.bind(1);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        shader.setUniformi("u_lights", 1);
        // Keep player silhouettes, collision boundaries, and attack cues readable away from lights.
        shader.setUniformf("u_ambient", .52f, .52f, .60f);
    }

    private static Texture createFalloff() {
        int size = 96;
        var pixels = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        try {
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    double distance = Math.hypot((x + .5) * 2 / size - 1, (y + .5) * 2 / size - 1);
                    double d = Math.min(1, distance);
                    int level = (int) Math.round((1 - d * d * (3 - 2 * d)) * 255);
                    pixels.drawPixel(x, y, level * 0x01010100 | 0xff);
                }
            }
            var texture = new Texture(pixels);
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            return texture;
        } finally {
            pixels.dispose();
        }
    }

    private static ShaderProgram createShader() {
        ShaderProgram program = new ShaderProgram(
            "attribute vec4 a_position; attribute vec2 a_texCoord0; uniform mat4 u_projTrans;"
                + " varying vec2 v_texCoords; void main(){ v_texCoords=a_texCoord0; gl_Position=u_projTrans*a_position; }",
            Gdx.files.internal("shaders/world-light.frag").readString());
        if (!program.isCompiled()) {
            String log = program.getLog();
            program.dispose();
            throw new IllegalStateException("World lighting shader could not compile: " + log);
        }
        return program;
    }

    @Override public void dispose() {
        try {
            shader.dispose();
            falloff.dispose();
        } finally {
            buffer.dispose();
        }
    }
}
