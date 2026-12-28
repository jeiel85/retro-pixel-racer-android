#ifdef GL_ES
precision mediump float;
#endif
varying vec2 v_uv;
uniform sampler2D u_picture;
uniform vec2 u_part;
void main() { gl_FragColor = vec4(texture2D(u_picture, v_uv * u_part).rgb, 1.0); }
