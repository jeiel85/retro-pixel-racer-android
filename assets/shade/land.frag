varying vec3 v_pos;
varying vec3 v_normal;
varying vec4 v_color;
varying vec2 v_uv;
varying float v_kind;
uniform sampler2D u_signs;
uniform vec3 u_beamAt;
uniform vec3 u_beamDir;
uniform float u_wet;

void main() {
    vec3 to = v_pos - u_eye; float far = length(to); vec3 look = to / far;
    vec3 c = v_color.rgb; vec3 n = normalize(v_normal); float near = clamp(1.0 - far / 95.0, 0.0, 1.0);
    float glow = 0.0; float k = floor(v_kind + .5);
    if (k == 11.0) { /* light on the road under a lamp */ float r = length(v_uv); if (bayer(gl_FragCoord.xy) > (1.0 - r) * u_lamp * .62 || far > 240.0) discard; gl_FragColor = vec4(mix(vec3(.86, .72, .46), u_fog, clamp((far - 60.0) / 200.0, 0.0, 1.0)), .1); return; }
    if (k == 12.0) { /* a shadow, or rubber on the road */ if (bayer(gl_FragCoord.xy) > v_color.a * 1.02 || far > 200.0) discard; gl_FragColor = vec4(c * mix(u_shade, u_sun, .2), .1); return; }
    if (k == 13.0) { /* wind, light: glows through */ if (bayer(gl_FragCoord.xy) > v_color.a * 1.02) discard; gl_FragColor = vec4(c, .1); return; }
    if (k == 1.0) { /* asphalt: grit, patches, two darker tracks where the tyres go */
        float g = hash(floor(v_uv * vec2(3.0, 6.0))); c *= 1.0 + (g - .5) * .16 * near;
        c *= 1.0 - .10 * step(.93, hash(floor(v_uv * vec2(.22, .7)) + 7.0)) * near;
        c *= mod(floor(v_uv.x / 6.0), 2.0) < 1.0 ? 1.0 : .965;
    } else if (k == 2.0) { /* grass, soil */
        float g = hash(floor(v_uv * vec2(2.2, 2.2))); c *= 1.0 + (step(.72, g) * .16 - step(g, .24) * .14) * near; c *= mod(floor(v_uv.x / 12.0), 2.0) < 1.0 ? 1.0 : .95;
    } else if (k == 6.0) { float g = hash(floor(v_uv * 3.1)); c *= 1.0 + (step(.66, g) * .20 - step(g, .30) * .16) * near; }
    else if (k == 8.0) { float g = hash(floor(v_uv * vec2(1.6, 1.6))); c *= 1.0 - .05 * step(.6, g); glow = step(.985, hash(floor(v_uv * 5.0) + floor(u_time * 3.0))) * near * .8; }
    float light = dot(n, u_sunDir);
    light = light > .52 ? 1.0 : (light > .06 ? .62 : .0);
    vec3 lit = c * mix(u_shade, u_sun, light);
    if (k == 3.0 || k == 9.0) { /* water moves, the salt pan lies still: both show the sky */
        vec3 r = vec3(look.x, abs(look.y), look.z);
        if (k == 3.0) { float w = hash(floor(vec2(v_uv.x * 1.2 + u_time * 1.4, v_uv.y * .55))); r.y += (w - .4) * .22; }
        else { float w = hash(floor(vec2(v_uv.x * .5, v_uv.y * 2.0))); r.y += (w - .5) * .025; }
        vec3 s = heaven(normalize(r), bayer(gl_FragCoord.xy)); float disc = dot(normalize(r), u_sunDir);
        s += u_sun * step(.985, disc) * .8;
        lit = mix(c * mix(u_shade, u_sun, .7), s, k == 3.0 ? .62 : .86);
        if (k == 3.0) { float t = hash(floor(vec2(v_uv.x * .9 - u_time * .7, v_uv.y * .7)) + 3.0); vec2 a = normalize(look.xz); float path = clamp(dot(a, normalize(u_sunDir.xz + .0001)) * 6.0 - 5.0, 0.0, 1.0); lit += u_sun * step(1.0 - path * .32 - .012, t) * .55; }
    } else if (k == 5.0) { vec4 t = texture2D(u_signs, v_uv); if (t.a < .5) discard; lit = t.rgb * mix(u_shade, u_sun, .82) + t.rgb * u_lamp * .35; }
    else if (k == 4.0) { lit = mix(lit, c * 1.25, u_lamp); }
    else if (k == 10.0) lit = c;
    else if (k == 7.0) { /* a front with windows: some are lit at night */
        vec2 cell = floor(v_uv); vec2 in_ = fract(v_uv); float w = step(.22, in_.x) * step(in_.x, .80) * step(.28, in_.y) * step(in_.y, .78);
        float h = hash(cell + floor(v_color.a * 50.0)); vec3 dark = mix(u_mid, u_top, .5) * .55; vec3 warm = h > .86 ? vec3(.75, .90, .95) : vec3(1.0, .80, .48);
        lit = mix(lit, mix(dark, warm, step(1.0 - .46 * u_lamp, h)), w * step(far, 330.0)); }
    /* the beams of the player's lamps */
    vec3 d = v_pos - u_beamAt; float along = dot(d, u_beamDir); float side = length(d - u_beamDir * along);
    float beam = u_lamp * step(.5, along) * clamp(1.0 - along / 46.0, 0.0, 1.0) * clamp(1.6 - side / (.9 + along * .22), 0.0, 1.0);
    if (k < 3.0 || k == 6.0 || k == 8.0) lit += c * vec3(1.0, .86, .58) * steps(clamp(beam, 0.0, 1.0), 4.0) * 1.15;
    if (k == 1.0 && u_wet > 0.0) { vec3 r = normalize(vec3(look.x, abs(look.y) + (hash(floor(v_uv * vec2(1.0, 3.0))) - .5) * .12, look.z)); lit = mix(lit, heaven(r, bayer(gl_FragCoord.xy)), u_wet * .42 * step(.45, hash(floor(v_uv * vec2(.16, .5))))); }
    lit += glow * u_sun * .5;
    float f = clamp((far - u_range.x) / (u_range.y - u_range.x), 0.0, 1.0); f = steps(f * f * (3.0 - 2.0 * f), 9.0);
    gl_FragColor = vec4(mix(lit, u_fog, f), .1);
}
