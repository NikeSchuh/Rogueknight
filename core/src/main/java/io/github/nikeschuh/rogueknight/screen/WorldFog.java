package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import io.github.nikeschuh.rogueknight.world.FogProfile;

/** Quarter-world-scale atmospheric density; final color mixes in world pixels before native UI. */
final class WorldFog implements Disposable {
    static final String FRAGMENT = "shaders/world-fog.frag";
    static final int WIDTH = WorldViewport.WIDTH / 4, HEIGHT = WorldViewport.HEIGHT / 4;
    private static final int TEXTURE_UNIT = 3;
    private final FrameBuffer buffer;
    private final Matrix4 projection = new Matrix4().setToOrtho2D(0, 0, WIDTH, HEIGHT);
    private final Matrix4 previousProjection = new Matrix4();
    private final ShaderProgram shader;
    private Texture sampled;
    private FogProfile profile = FogProfile.CLEAR;

    WorldFog(String fragment) {
        shader = createShader(fragment);
        try {
            buffer = new FrameBuffer(Pixmap.Format.RGBA8888, WIDTH, HEIGHT, false);
        } catch (RuntimeException | Error failure) {
            WorldEffects.disposeAfterFailure(failure, shader);
            throw failure;
        }
    }

    void render(SpriteBatch batch, Texture white, FogProfile atmosphere, boolean enabled, double left, double bottom,
                float roomWidth, float roomHeight, double playerX, double playerY) {
        profile = FogProfile.CLEAR;
        if (!enabled || atmosphere.density() == 0f) return;
        previousProjection.set(batch.getProjectionMatrix());
        var previousShader = batch.getShader();
        boolean blending = batch.isBlendingEnabled();
        buffer.begin();
        try {
            batch.setProjectionMatrix(projection);
            batch.setShader(shader);
            batch.disableBlending();
            batch.begin();
            try {
                shader.setUniformf("u_raster", WIDTH, HEIGHT);
                shader.setUniformf("u_view", (float) left, (float) bottom, WorldViewport.WIDTH, WorldViewport.HEIGHT);
                shader.setUniformf("u_room", roomWidth, roomHeight);
                shader.setUniformf("u_player", (float) playerX, (float) playerY);
                batch.draw(white, 0, 0, WIDTH, HEIGHT);
            } finally {
                batch.end();
            }
            profile = atmosphere;
        } finally {
            batch.setShader(previousShader);
            batch.setProjectionMatrix(previousProjection);
            if (blending) batch.enableBlending();
            buffer.end();
        }
    }

    void bindForComposite(ShaderProgram composite) {
        var texture = buffer.getColorBufferTexture();
        if (sampled != texture) {
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            sampled = texture;
        }
        texture.bind(TEXTURE_UNIT);
        composite.setUniformi("u_fog", TEXTURE_UNIT);
        composite.setUniformf("u_fogTint", profile.red(), profile.green(), profile.blue());
        composite.setUniformf("u_fogDensity", profile.density());
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
    }

    private static ShaderProgram createShader(String fragment) {
        return WorldEffects.shader(FRAGMENT,
            "attribute vec4 a_position; attribute vec2 a_texCoord0; uniform mat4 u_projTrans;"
                + " varying vec2 v_texCoords; varying vec2 v_raster;"
                + " void main(){ v_texCoords=a_texCoord0; v_raster=a_position.xy; gl_Position=u_projTrans*a_position; }",
            fragment);
    }

    @Override public void dispose() {
        WorldEffects.disposeAll(buffer, shader);
    }
}
