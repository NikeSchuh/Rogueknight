#ifdef GL_ES
precision mediump float;
#endif
varying vec2 v_texCoords;
varying vec2 v_raster;
uniform sampler2D u_texture;
uniform vec2 u_raster;
uniform vec4 u_view;
uniform vec2 u_room;
uniform vec2 u_player;

// Soft, continuous density islands in room space, anchored independently of the camera.
float bank(vec2 point, vec2 center, vec2 radius) {
    return 1.0 - smoothstep(0.10, 1.0, length((point - center) / radius));
}

void main() {
    vec2 p = u_view.xy + v_raster / u_raster * u_view.zw;
    vec2 uv = p / u_room;
    float edgeDistance = min(min(p.x, p.y), min(u_room.x - p.x, u_room.y - p.y));
    float edge = smoothstep(2.0, 42.0, edgeDistance);
    float pockets =
        0.55 * bank(uv, vec2(0.20, 0.27), vec2(0.30, 0.24))
        + 0.46 * bank(uv, vec2(0.70, 0.68), vec2(0.44, 0.28))
        + 0.38 * bank(uv, vec2(0.82, 0.29), vec2(0.34, 0.23))
        + 0.40 * bank(uv, vec2(0.27, 0.80), vec2(0.38, 0.28));
    float nearby = 0.30 + 0.70 * smoothstep(20.0, 84.0, length(p - u_player));
    float density = edge * nearby * min(1.0, 0.28 + pockets);
    gl_FragColor = vec4(vec3(density * texture2D(u_texture, v_texCoords).a), 1.0);
}
