attribute vec3 a_position;
attribute vec3 a_normal;
attribute vec4 a_color;
attribute vec2 a_texCoord0;
attribute float a_kind;
uniform mat4 u_all;
varying vec3 v_pos;
varying vec3 v_normal;
varying vec4 v_color;
varying vec2 v_uv;
varying float v_kind;
void main() { v_pos = a_position; v_normal = a_normal; v_color = a_color; v_uv = a_texCoord0; v_kind = a_kind; gl_Position = u_all * vec4(a_position, 1.0); }
