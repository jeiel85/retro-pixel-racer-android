attribute vec3 a_position;
attribute vec3 a_normal;
attribute vec3 a_texCoord0;
uniform mat4 u_all;
uniform mat4 u_model;
varying vec3 v_pos;
varying vec3 v_normal;
varying vec3 v_mat;
varying vec3 v_own;
void main() { vec4 p = u_model * vec4(a_position, 1.0); v_pos = p.xyz; v_own = a_position; v_normal = (u_model * vec4(a_normal, 0.0)).xyz; v_mat = a_texCoord0; gl_Position = u_all * p; }
