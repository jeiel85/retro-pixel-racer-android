attribute vec3 a_position;
attribute vec4 a_color;
attribute float a_size;
uniform mat4 u_all;
uniform float u_scale;
varying vec4 v_color;
void main() { gl_Position = u_all * vec4(a_position, 1.0); v_color = a_color; gl_PointSize = clamp(floor(a_size * u_scale / gl_Position.w + .5), 1.0, 13.0); }
