#ifdef GL_ES
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
#endif
uniform vec3 u_eye;
uniform vec3 u_sunDir;
uniform vec3 u_sun;
uniform vec3 u_shade;
uniform vec3 u_fog;
uniform vec3 u_top;
uniform vec3 u_mid;
uniform vec3 u_low;
uniform vec2 u_range;
uniform float u_lamp;
uniform float u_time;

float bayer(vec2 p) {
    vec2 a = mod(floor(p), 2.0); vec2 b = mod(floor(p * .5), 2.0);
    float x = a.x + a.y - 2.0 * a.x * a.y; float y = b.x + b.y - 2.0 * b.x * b.y;
    return (4.0 * (2.0 * x + a.y) + (2.0 * y + b.y)) / 16.0 + .03125;
}
float hash(vec2 p) { p = mod(p, 311.0); vec3 q = fract(vec3(p.xyx) * .1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float steps(float v, float n) { return floor(v * n + bayer(gl_FragCoord.xy)) / n; }

/* The sky in a direction: three colours over one another in bands, and the sun. */
vec3 heaven(vec3 d, float grain) {
    float h = max(d.y, 0.0);
    float a = clamp(h / .16, 0.0, 1.0); float b = clamp((h - .16) / .55, 0.0, 1.0);
    float k = grain; a = floor(a * 7.0 + k) / 7.0; b = floor(b * 7.0 + k) / 7.0;
    vec3 c = mix(mix(u_low, u_mid, a), u_top, b);
    float s = dot(d, u_sunDir);
    float glow = clamp((s - .86) / .14, 0.0, 1.0); glow = floor(glow * glow * 5.0 + k) / 5.0;
    c += u_sun * glow * .22;
    return c;
}
