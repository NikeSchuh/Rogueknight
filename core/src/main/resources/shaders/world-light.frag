#ifdef GL_ES
precision mediump float;
#endif
varying vec2 v_texCoords;
uniform sampler2D u_texture;
uniform sampler2D u_lights;
uniform sampler2D u_emissive;
uniform sampler2D u_fog;
uniform vec3 u_fogTint;
uniform float u_fogDensity;
uniform float u_emissiveEnabled;
uniform vec3 u_ambient;

void main() {
    vec4 world = texture2D(u_texture, v_texCoords);
    vec3 exposure = u_ambient + texture2D(u_lights, v_texCoords).rgb;
    vec3 shaded = clamp(world.rgb * exposure, 0.0, 1.0);
    // Limit the lift and only use remaining channel headroom, even for stacked emitters.
    vec4 effects = texture2D(u_emissive, v_texCoords) * u_emissiveEnabled;
    vec3 emission = min(vec3(0.28), effects.rgb);
    vec3 lit = shaded + emission * (1.0 - shaded);
    if (u_fogDensity > 0.0) {
        float fog = texture2D(u_fog, v_texCoords).r * u_fogDensity * (1.0 - effects.a);
        lit = mix(lit, u_fogTint, fog);
    }
    gl_FragColor = vec4(lit, world.a);
}
