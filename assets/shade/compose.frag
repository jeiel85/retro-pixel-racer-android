/* The picture as it was drawn, with a dark line around every car, streaks at the edges when it is fast, and a flash. */
varying vec2 v_uv;
uniform sampler2D u_picture;
uniform vec2 u_size;
uniform float u_rush;
uniform vec4 u_flash;
uniform float u_grey;
void main() {
    vec2 px = 1.0 / u_size; vec4 p = texture2D(u_picture, v_uv); vec3 c = p.rgb;
    float a = texture2D(u_picture, v_uv + vec2(px.x, 0.0)).a; float b = texture2D(u_picture, v_uv - vec2(px.x, 0.0)).a; float d = texture2D(u_picture, v_uv + vec2(0.0, px.y)).a; float e = texture2D(u_picture, v_uv - vec2(0.0, px.y)).a;
    float top = max(max(a, b), max(d, e));
    if (top > .45 && top > p.a + .02) c = c * .22 + vec3(.02, .02, .05);
    if (u_rush > 0.0) {
        vec2 q = (floor(v_uv * u_size) + .5 - u_size * vec2(.5, .64)) / u_size.x; float r = length(q * vec2(1.0, .72)); float ang = floor(atan(q.y, q.x) * 26.0); float h = hash(vec2(ang, floor(u_time * 14.0)));
        float streak = step(1.0 - .20 * u_rush, h) * step(.40 + .28 * fract(h * 37.0), r); c = mix(c, min(c * 1.25 + .22, vec3(1.0)), streak * .6);
    }
    c = mix(c, vec3(dot(c, vec3(.3, .59, .11))) * vec3(.92, .96, 1.04), u_grey);
    c = mix(c, u_flash.rgb, u_flash.a);
    gl_FragColor = vec4(c, 1.0);
}
