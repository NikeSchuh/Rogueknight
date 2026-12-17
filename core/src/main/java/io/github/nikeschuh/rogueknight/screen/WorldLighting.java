package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.GLFrameBuffer.FrameBufferBuilder;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ScreenUtils;

import io.github.nikeschuh.rogueknight.world.FogProfile;
import io.github.nikeschuh.rogueknight.world.LightOcclusion.Prepared;
import io.github.nikeschuh.rogueknight.world.LightingPresets;
import io.github.nikeschuh.rogueknight.world.PointLight;

import java.util.function.Function;

/** Additive illumination in world-pixel space, sampled only by the world composite. */
final class WorldLighting implements Disposable {
    private static final int SHADOW_BIT = 1;
    static final String FRAGMENT = "shaders/world-light.frag";
    private final FrameBuffer buffer;
    private final WorldEmissive emissive;
    private final WorldFog fog;
    private final ShapeRenderer shadowMesh;
    private final Texture falloff;
    private final ShaderProgram shader;
    private final Color previous = new Color();
    private Texture sampled;
    private LightingPresets.Ambient ambient = LightingPresets.DEFAULT;

    WorldLighting() { this(WorldEffects::source); }

    WorldLighting(Function<String, String> fragments) {
        ShaderProgram program = null;
        WorldFog fogPass = null;
        FrameBuffer target = null;
        WorldEmissive emissivePass = null;
        ShapeRenderer mesh = null;
        Texture gradient = null;
        try {
            program = createShader(fragments.apply(FRAGMENT));
            fogPass = new WorldFog(fragments.apply(WorldFog.FRAGMENT));
            target = new FrameBufferBuilder(WorldViewport.WIDTH, WorldViewport.HEIGHT)
                .addBasicColorTextureAttachment(Pixmap.Format.RGBA8888)
                .addBasicStencilRenderBuffer()
                .build();
            emissivePass = new WorldEmissive();
            mesh = new ShapeRenderer();
            gradient = createFalloff();
        } catch (RuntimeException | Error failure) {
            WorldEffects.disposeAfterFailure(failure, gradient, mesh, emissivePass, target, fogPass, program);
            throw failure;
        }
        shader = program;
        fog = fogPass;
        buffer = target;
        emissive = emissivePass;
        shadowMesh = mesh;
        falloff = gradient;
    }

    void render(SpriteBatch batch, Iterable<Prepared> lights, double left, double bottom) {
        int src = batch.getBlendSrcFunc(), dst = batch.getBlendDstFunc();
        int srcAlpha = batch.getBlendSrcFuncAlpha(), dstAlpha = batch.getBlendDstFuncAlpha();
        previous.set(batch.getColor());
        boolean blending = batch.isBlendingEnabled();
        buffer.begin();
        try {
            ScreenUtils.clear(0, 0, 0, 0);
            batch.enableBlending();
            batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE);
            shadowMesh.setProjectionMatrix(batch.getProjectionMatrix());
            for (var prepared : lights) {
                var light = prepared.light();
                if (!visible(light, left, bottom)) continue;
                if (!prepared.shadow().isEmpty()) maskShadow(prepared);
                try {
                    drawLight(batch, light);
                } finally {
                    Gdx.gl.glDisable(GL20.GL_STENCIL_TEST);
                }
            }
        } finally {
            Gdx.gl.glDisable(GL20.GL_STENCIL_TEST);
            Gdx.gl.glStencilMask(0xff);
            batch.setColor(previous);
            batch.setBlendFunctionSeparate(src, dst, srcAlpha, dstAlpha);
            if (!blending) batch.disableBlending();
            buffer.end();
        }
    }

    private static boolean visible(PointLight light, double left, double bottom) {
        double radius = light.radius();
        return light.x() + radius > left && light.x() - radius < left + WorldViewport.WIDTH
            && light.y() + radius > bottom && light.y() - radius < bottom + WorldViewport.HEIGHT;
    }

    private void maskShadow(Prepared prepared) {
        var gl = Gdx.gl;
        gl.glEnable(GL20.GL_STENCIL_TEST);
        gl.glStencilMask(SHADOW_BIT);
        gl.glClearStencil(0);
        gl.glClear(GL20.GL_STENCIL_BUFFER_BIT);
        gl.glStencilFunc(GL20.GL_ALWAYS, SHADOW_BIT, SHADOW_BIT);
        gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_REPLACE);
        gl.glColorMask(false, false, false, false);
        try {
            shadowMesh.begin(ShapeRenderer.ShapeType.Filled);
            try {
                for (var t : prepared.shadow()) shadowMesh.triangle(t.ax(), t.ay(), t.bx(), t.by(), t.cx(), t.cy());
            } finally {
                shadowMesh.end();
            }
        } finally {
            gl.glColorMask(true, true, true, true);
        }
        // This light alone ignores the masked pixels. Previously accumulated RGB is unchanged.
        gl.glStencilFunc(GL20.GL_EQUAL, 0, SHADOW_BIT);
        gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_KEEP);
    }

    private void drawLight(SpriteBatch batch, PointLight light) {
        float strength = light.intensity();
        float radius = light.radius();
        batch.setColor(light.red() * strength, light.green() * strength, light.blue() * strength, 1);
        batch.begin();
        try {
            batch.draw(falloff, light.x() - radius, light.y() - radius, radius * 2, radius * 2);
        } finally {
            batch.end();
        }
    }

    void renderEmissive(SpriteBatch batch, Runnable sources, Runnable protection) {
        renderEmissive(batch, sources, protection, null);
    }

    void renderEmissive(SpriteBatch batch, Runnable sources, Runnable emissionProtection, Runnable fogProtection) {
        emissive.render(batch, sources, emissionProtection, fogProtection);
    }

    void renderFog(SpriteBatch batch, Texture white, FogProfile profile, boolean enabled, double left, double bottom,
                   float roomWidth, float roomHeight, double playerX, double playerY) {
        fog.render(batch, white, profile, enabled, left, bottom, roomWidth, roomHeight, playerX, playerY);
    }

    void ambient(LightingPresets.Ambient ambient) { this.ambient = ambient; }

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
        emissive.bindForComposite(shader);
        fog.bindForComposite(shader);
        // Keep player silhouettes, collision boundaries, and attack cues readable away from lights.
        shader.setUniformf("u_ambient", ambient.red(), ambient.green(), ambient.blue());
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

    private static ShaderProgram createShader(String fragment) {
        return WorldEffects.shader(FRAGMENT,
            "attribute vec4 a_position; attribute vec2 a_texCoord0; uniform mat4 u_projTrans;"
                + " varying vec2 v_texCoords; void main(){ v_texCoords=a_texCoord0; gl_Position=u_projTrans*a_position; }",
            fragment);
    }

    @Override public void dispose() {
        WorldEffects.disposeAll(falloff, shadowMesh, emissive, buffer, fog, shader);
    }
}
