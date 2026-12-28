attribute vec2 a_position;
uniform vec3 u_right;
uniform vec3 u_up;
uniform vec3 u_fwd;
varying vec3 v_dir;
void main() { v_dir = u_fwd + u_right * a_position.x + u_up * a_position.y; gl_Position = vec4(a_position, .9999, 1.0); }
