#ifdef GL_ES
precision mediump float;
#endif
varying vec2 v_texCoords;
uniform sampler2D u_texture;
uniform sampler2D u_lights;
uniform sampler2D u_emissive;
uniform float u_emissiveEnabled;
uniform vec3 u_ambient;

void main() {
    vec4 world = texture2D(u_texture, v_texCoords);
    vec3 exposure = u_ambient + texture2D(u_lights, v_texCoords).rgb;
    vec3 shaded = clamp(world.rgb * exposure, 0.0, 1.0);
    // Limit the lift and only use remaining channel headroom, even for stacked emitters.
    vec3 emission = min(vec3(0.28), texture2D(u_emissive, v_texCoords).rgb * u_emissiveEnabled);
    gl_FragColor = vec4(shaded + emission * (1.0 - shaded), world.a);
}
