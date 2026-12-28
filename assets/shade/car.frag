varying vec3 v_pos;
varying vec3 v_normal;
varying vec3 v_mat;
varying vec3 v_own;
uniform vec3 u_mat[13];
uniform sampler2D u_digits;
uniform float u_number;
uniform float u_brake;
uniform float u_heat;
uniform float u_ghost;
uniform float u_white;
uniform float u_id;
uniform vec3 u_beamAt;
uniform vec3 u_beamDir;
void main() {
    if (u_ghost > 0.0 && mod(floor(gl_FragCoord.x) + floor(gl_FragCoord.y), 2.0) < 1.0) discard;
    int m = int(v_mat.x + .5); vec3 c = u_mat[0];
    for (int i = 1; i < 13; i++) if (i == m) c = u_mat[i];
    vec3 n = normalize(v_normal); float light = dot(n, u_sunDir); light = light > .5 ? 1.0 : (light > .02 ? .62 : (n.y > .5 ? .35 : .0));
    if (m == 10 && u_number > 0.0) {
        float tens = floor(u_number / 10.0); float ones = u_number - tens * 10.0; float w = tens > 0.0 ? 11.0 : 5.0; vec2 p = vec2(v_mat.y * 13.0 - (13.0 - w) * .5, v_mat.z * 9.0 - 1.0);
        float d = -1.0; if (p.x >= 0.0 && p.x < w && p.y >= 0.0 && p.y < 7.0) { if (tens > 0.0 && p.x < 5.0) d = tens; else if (tens > 0.0 && p.x >= 6.0) { d = ones; p.x -= 6.0; } else if (tens < 1.0) d = ones; }
        if (d >= 0.0 && texture2D(u_digits, vec2((d * 6.0 + p.x) / 64.0, p.y / 8.0)).a > .5) c = u_mat[4] * .75;
    }
    vec3 lit = c * mix(u_shade, u_sun, light);
    if (m == 2) { vec3 to = normalize(v_pos - u_eye); vec3 r = reflect(to, n); lit = mix(lit, heaven(normalize(vec3(r.x, abs(r.y), r.z)), .5), .30); lit += u_sun * step(.80, fract((v_own.x + v_own.y * 1.3) * .8 + .15)) * .07; }
    if (m == 4) lit = c * (.62 + .35 * u_lamp + .9 * u_brake);
    if (m == 5) lit = c * (.8 + .4 * u_lamp);
    if (m == 0 && light > .9) { vec3 to = normalize(v_pos - u_eye); float s = dot(reflect(to, n), u_sunDir); lit += u_sun * step(.90, s) * .35; }
    vec3 d = v_pos - u_beamAt; float along = dot(d, u_beamDir); float side = length(d - u_beamDir * along);
    float beam = u_lamp * step(1.0, along) * clamp(1.0 - along / 46.0, 0.0, 1.0) * clamp(1.6 - side / (.9 + along * .22), 0.0, 1.0) * clamp(-dot(n, u_beamDir) + .35, 0.0, 1.0);
    lit += c * vec3(1.0, .86, .58) * steps(clamp(beam, 0.0, 1.0), 4.0) * 1.1;
    if (u_heat > 0.0) { float w = hash(floor(vec2(v_own.z * 5.0 + u_time * 22.0, v_own.x * 4.0))); float e = clamp(u_heat * (1.25 - (v_own.z + 1.9) * .30) , 0.0, 1.0); vec3 fire = w > .55 ? vec3(1.0, .93, .62) : vec3(1.0, .62, .18); lit = mix(lit, fire, step(1.0 - e * .55, w) * .9); lit += vec3(.32, .13, .02) * u_heat; }
    float far = length(v_pos - u_eye); float f = clamp((far - u_range.x) / (u_range.y - u_range.x), 0.0, 1.0); f = steps(f * f * (3.0 - 2.0 * f), 9.0);
    if (m == 4 && u_lamp > .5) f *= .45;
    lit = mix(lit, u_fog, f);
    gl_FragColor = vec4(mix(lit, vec3(1.0), u_white), u_id);
}
