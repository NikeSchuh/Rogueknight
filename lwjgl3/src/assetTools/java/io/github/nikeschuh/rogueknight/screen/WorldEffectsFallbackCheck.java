package io.github.nikeschuh.rogueknight.screen;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.HdpiMode;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.ScreenUtils;
import io.github.nikeschuh.rogueknight.world.FogProfile;
import org.lwjgl.opengl.GL;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

/** Real GL compiler failures, fallback playback, and two consecutively created desktop contexts. */
public final class WorldEffectsFallbackCheck extends ApplicationAdapter {
    private final Object[] lastCapabilities;

    private WorldEffectsFallbackCheck(Object[] lastCapabilities) { this.lastCapabilities = lastCapabilities; }

    public static void main(String[] args) {
        var capabilities = new Object[1];
        for (int generation = 1; generation <= 2; generation++) {
            var config = new Lwjgl3ApplicationConfiguration();
            config.setTitle("Rogueknight fallback context " + generation);
            config.setWindowedMode(640, 360);
            config.setHdpiMode(HdpiMode.Pixels);
            config.disableAudio(true);
            new Lwjgl3Application(new WorldEffectsFallbackCheck(capabilities), config);
        }
        System.out.println("World effects: all paths passed in two separate real OpenGL contexts.");
    }

    @Override public void create() {
        require(lastCapabilities[0] != GL.getCapabilities(), "Driver context was not recreated");
        lastCapabilities[0] = GL.getCapabilities();
    }

    @Override public void render() {
        var batch = new SpriteBatch();
        var world = new WorldFramebuffer();
        var effects = new WorldEffects(false);
        var bounds = new WorldViewport.Bounds(0, 0, 640, 360);
        var pixels = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixels.drawPixel(0, 0, 0xffffffff);
        var white = new Texture(pixels);
        pixels.dispose();
        try {
            var defaultShader = batch.getShader();
            world.begin();
            try {
                ScreenUtils.clear(1, 0, 1, 1);
                batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0, 640, 360));
                batch.begin();
                batch.setColor(0, 1, 0, 1);
                batch.draw(white, 24, 24, 16, 16);
                batch.setColor(1, 1, 1, 1);
                batch.end();
            } finally {
                world.end();
            }

            var lighting = effects.forFrame(true);
            require(lighting != null && lighting == effects.forFrame(true), "Full path did not reuse resources");
            lighting.render(batch, List.of(), 0, 0);
            world.present(batch, bounds, lighting);
            require(redAt(0, 0) >= 130 && redAt(0, 0) <= 135, "Full path lost ambient effects");
            require(batch.getShader() == defaultShader, "Full shader leaked into HUD rendering");
            lighting.renderFog(batch, white, new FogProfile(0x637787, .4f), true, 0, 0, 640, 360, 320, 180);
            world.present(batch, bounds, lighting);
            int program = lighting.shader().getHandle();
            int[] targets = new int[3];
            for (int i = 0; i < targets.length; i++) {
                Gdx.gl.glActiveTexture(GL20.GL_TEXTURE1 + i);
                targets[i] = org.lwjgl.opengl.GL11.glGetInteger(GL20.GL_TEXTURE_BINDING_2D);
            }
            Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);

            // A Low frame deliberately arrives with a non-default caller shader: the world
            // still uses SpriteBatch's own shader and restores caller state on return.
            batch.setShader(lighting.shader());
            world.present(batch, bounds);
            require(redAt(0, 0) == 255, "Low world inherited the caller's custom shader");
            require(batch.getShader() == lighting.shader(), "World presentation changed caller shader state");
            batch.setShader(null);
            require(effects.forFrame(false) == null, "Low did not disable all effects");
            require(!Gdx.gl.glIsProgram(program), "Composite shader survived switching to Low");
            for (int target : targets) require(target != 0 && !Gdx.gl.glIsTexture(target), "A pass texture leaked in Low");
            verifyFallback(world, batch, bounds);

            var afterToggle = effects.forFrame(true);
            require(afterToggle != null && afterToggle != lighting, "Full did not return after Low");
            int afterToggleProgram = afterToggle.shader().getHandle();
            effects.dispose(); // Production pause releases the optional renderer before context loss.
            require(!Gdx.gl.glIsProgram(afterToggleProgram) && effects.forFrame(true) != afterToggle,
                "Resume did not rebuild the released shader");
            effects.dispose();

            verifyRejectedShaders(world, batch, bounds, WorldLighting.FRAGMENT, "not GLSL");
            verifyRejectedShaders(world, batch, bounds, WorldFog.FRAGMENT, "not GLSL");
            verifyRejectedShaders(world, batch, bounds, WorldFog.FRAGMENT,
                "varying vec3 v_raster; void main(){ gl_FragColor=vec4(v_raster,1.0); }");
            require(Gdx.gl.glGetError() == GL20.GL_NO_ERROR, "Fallback leaked an OpenGL error");
        } finally {
            effects.dispose();
            white.dispose();
            world.dispose();
            batch.dispose();
        }
        Gdx.app.exit();
    }

    private static void verifyRejectedShaders(WorldFramebuffer world, SpriteBatch batch, WorldViewport.Bounds bounds,
                                              String badPath, String invalidShader) {
        var nativeGl = Gdx.gl20;
        var shaders = new ArrayList<Integer>();
        var programs = new ArrayList<Integer>();
        // Record actual allocations made by the driver, including rejected fragment and link objects.
        var tracking = (GL20) Proxy.newProxyInstance(GL20.class.getClassLoader(), new Class<?>[]{GL20.class},
            (proxy, method, args) -> {
                try {
                    Object result = method.invoke(nativeGl, args);
                    if (method.getName().equals("glCreateShader")) shaders.add((Integer) result);
                    if (method.getName().equals("glCreateProgram")) programs.add((Integer) result);
                    return result;
                } catch (InvocationTargetException problem) {
                    throw problem.getCause();
                }
            });
        var denied = new WorldEffects(path -> path.equals(badPath) ? invalidShader : WorldEffects.source(path));
        Gdx.gl20 = tracking;
        try {
            require(denied.forFrame(false) == null && shaders.isEmpty() && programs.isEmpty(),
                "Low attempted to compile optional shaders");
            require(denied.forFrame(true) == null && !shaders.isEmpty(), "Rejected shader did not fall back");
            int tries = shaders.size();
            require(denied.forFrame(true) == null && tries == shaders.size(), "Retried the same failure every frame");
        } finally {
            Gdx.gl20 = nativeGl;
            denied.dispose();
        }
        for (int shader : shaders) require(!nativeGl.glIsShader(shader), "Failed initialization leaked a GL shader");
        for (int program : programs) require(!nativeGl.glIsProgram(program), "Failed initialization leaked a GL program");
        verifyFallback(world, batch, bounds);
    }

    private static void verifyFallback(WorldFramebuffer world, SpriteBatch batch, WorldViewport.Bounds bounds) {
        world.present(batch, bounds);
        require(redAt(0, 0) == 255 && redAt(27, 27) == 0, "Default shader lost the room or hazard marker");
    }

    private static int redAt(int x, int y) { return ScreenUtils.getFrameBufferPixels(x, y, 1, 1, false)[0] & 255; }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
