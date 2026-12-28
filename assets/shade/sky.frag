varying vec3 v_dir;
uniform sampler2D u_far;
uniform sampler2D u_clouds;
uniform vec3 u_land;
uniform float u_cloudy;
uniform float u_stars;
void main() {
    vec3 d = normalize(v_dir); float g = bayer(gl_FragCoord.xy); vec3 c = heaven(d, g); float round_ = atan(d.x, d.z) / 6.2831853;
    float s = dot(d, u_sunDir);
    if (u_stars > 0.0 && d.y > .12) { vec2 q = floor(vec2(round_ * 900.0, d.y * 260.0)); float h = hash(q + 40.0); c += vec3(.75, .82, .95) * step(.9965, h) * u_stars * (.5 + .5 * step(.4, fract(h * 91.0 + u_time * .3))); }
    vec3 disc = u_stars > .5 ? vec3(.93, .95, .90) : min(u_sun * 1.25 + .12, vec3(1.0));
    if (s > (u_stars > .5 ? .99905 : .9982)) c = disc;
    /* clouds, drifting */
    vec2 cu = vec2(round_ * 2.0 + u_time * .0012, 1.0 - (d.y - .07) / .42);
    if (cu.y > 0.0 && cu.y < 1.0) { vec4 t = texture2D(u_clouds, cu); if (t.a > .5 && t.b <= u_cloudy) { vec3 dark = mix(c, u_shade, .35); vec3 lightC = mix(u_low, u_sun, .55); c = t.r > .75 ? lightC : (t.r > .4 ? mix(dark, lightC, .5) : dark); } }
    /* hills and towers on the horizon */
    float v = (d.y + .012) / .30; vec4 t = texture2D(u_far, vec2(round_ * 2.0, 1.0 - v));
    if (v > 0.0 && v < 1.0 && t.a > .5) { float depth = t.r; vec3 l = mix(u_fog, u_land * mix(u_shade, u_sun, t.g > .5 ? .75 : .12), depth); if (t.b > .5) l = mix(l, vec3(1.0, .82, .5), u_lamp * step(.4, hash(floor(vec2(round_ * 2048.0, v * 96.0))))); c = l; }
    if (v <= 0.0) c = u_fog;
    gl_FragColor = vec4(c, 0.0);
}
