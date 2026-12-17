#ifdef GL_ES
precision mediump float;
#endif
varying vec2 v_texCoords;
uniform sampler2D u_texture;
uniform sampler2D u_lights;
uniform vec3 u_ambient;

void main() {
    vec4 world = texture2D(u_texture, v_texCoords);
    vec3 exposure = u_ambient + texture2D(u_lights, v_texCoords).rgb;
    gl_FragColor = vec4(world.rgb * exposure, world.a);
}
