package com.karelisio.astre.sky

import org.intellij.lang.annotations.Language

/**
 * Le fond du ciel, pixel par pixel : lumière du jour et du crépuscule, Voie lactée, Soleil, Lune, montagnes et sol.
 * Couleurs linéaires jusqu'à la dernière étape. Directions : x est, y nord, z haut.
 */
@Language("AGSL")
internal const val SKY_SHADER = NOISE + ROCK + """
uniform float2 center;
uniform float scale;
uniform float bend;          // voir Viewpoint.bend
uniform float3x3 toSky;      // écran -> ciel
uniform float3x3 toEquator;  // écran -> équatorial J2000
uniform float3 sun;
uniform float3 sunTint;
uniform float sunRadius;
uniform float3 moon;
uniform float3 moonLight;    // de la Lune vers le Soleil
uniform float3x3 moonFrame;    // ciel -> globe lunaire, par lignes : se multiplie à gauche
uniform float3 moonTint;
uniform float moonRadius;
uniform float moonGlow;
uniform float dark;          // 1 : nuit noire
uniform float day;           // 1 : plein jour
uniform float land;          // 1 : montagnes et sol, 0 : le ciel continue dessous
uniform float red;           // 1 : nuit rouge
uniform float3 wave;         // astre d'où part l'onde, dans le repère de l'écran
uniform float4 crest;        // rayon, épaisseur, lumière et poussée de l'onde : voir Wave
uniform shader light;
uniform shader relief;
uniform shader milkyWay;

float angle(float3 a, float3 b) { return 2.0 * asin(min(length(a - b) * 0.5, 1.0)); }

float3 skyLight(float2 heading, float altitude) {
    float away = angle(float3(heading, 0.0), float3(normalize(sun.xy + 1e-6), 0.0)) / PI;
    float3 air = light.eval(float2(away * 63.0 + 0.5, sqrt(clamp(altitude, 0.0, PI / 2.0) / (PI / 2.0)) * 31.0 + 0.5)).rgb;
    // Nuit : bleu profond, plus clair vers l'horizon.
    float low = 1.0 - clamp(altitude / 1.2, 0.0, 1.0);
    return air + mix(float3(0.0011, 0.0022, 0.0125), float3(0.0060, 0.0135, 0.0420), low * low * low);
}

half4 main(float2 p) {
    float2 q = (p - center) / scale;
    float s = dot(q, q);
    float depth = (sqrt(1.0 + s - s * bend * bend) - s * bend) / (1.0 + s);
    float3 view = float3((bend + depth) * float2(q.x, -q.y), depth);
    float ring = 0.0;
    float fine = 0.0;
    if (crest.z > 0.0) {
        // Le ciel entier se soulève au passage de l'onde, comme une eau.
        float along = clamp(dot(view, wave), -1.0, 1.0);
        float ahead = acos(along) - crest.x;
        float edge = ahead / (crest.y * (ahead > 0.0 ? 0.55 : 1.3));
        ring = exp(-edge * edge);
        view = normalize(view + (wave - view * along) / max(sqrt(1.0 - along * along), 0.02) * ring * crest.w);
        ring *= crest.z;
        ahead /= ahead > 0.0 ? 0.004 : 0.012;
        fine = exp(-ahead * ahead) * crest.z;
    }
    float3 d = toSky * view;
    float pixel = (bend + depth) / scale;
    float altitude = asin(clamp(d.z, -1.0, 1.0));
    float2 heading = normalize(d.xy + 1e-6);
    float3 color = skyLight(heading, altitude);

    if (dark > 0.0) {
        float3 e = toEquator * view;
        float glow = milkyWay.eval(float2(fract(atan(e.y, e.x) / (2.0 * PI)) * 2048.0,
            (0.5 - asin(clamp(e.z, -1.0, 1.0)) / PI) * 1024.0)).r;
        if (glow > 0.01) {
            // Nuages d'étoiles et filaments de poussière, plus fins que la texture.
            float cloud = 0.5 * noise(e * 14.0 + e.yzx * 9.0 + 40.0) + 0.3 * noise(e * 37.0 - e.zxy * 21.0 + 90.0) + 0.2 * noise(e * 90.0 + e.yzx * 50.0 + 200.0);
            glow *= 0.50 + 1.6 * cloud * cloud;
            color += mix(float3(0.24, 0.46, 1.0), float3(0.74, 0.79, 1.0), min(glow * 1.2, 1.0)) * (0.042 * glow + 0.078 * glow * glow)
                * dark * smoothstep(-0.02, 0.30, altitude);
        }
    }

    float toSun = angle(d, sun);
    // Heure dorée : le Soleil bas embrase l'horizon de son côté.
    float gold = (1.0 - smoothstep(0.02, 0.24, sun.z)) * smoothstep(-0.14, -0.02, sun.z)
        * exp(-toSun * 1.5) * exp(-max(altitude, 0.0) * 3.0);
    color = color * mix(float3(1.0), float3(1.25, 0.72, 0.34), min(gold * 1.5, 1.0)) + float3(0.50, 0.17, 0.03) * gold;
    float sunUp = smoothstep(-0.06, 0.02, sun.z);
    color += sunTint * sunUp * (2.6 * exp(-toSun * 38.0) + 0.45 * exp(-toSun * 11.0) + 0.07 * exp(-toSun * 3.5));
    color += (0.4 + 0.6 * sunTint) * 14.0 * clamp((sunRadius - toSun) / pixel + 0.5, 0.0, 1.0);

    float toMoon = angle(d, moon);
    float3 moonColor = moonTint * float3(1.0, 0.97, 0.90);
    float disc = clamp((moonRadius - toMoon) / pixel + 0.5, 0.0, 1.0);
    float halo = max(toMoon - moonRadius, 0.0);
    color += (0.5 * moonColor + float3(0.36, 0.42, 0.5)) * moonGlow * (1.0 - disc) * (0.12 * exp(-halo * 26.0) + 0.007 * exp(-halo * 4.0));
    if (disc > 0.0) {
        float3 across = (d - moon * dot(d, moon)) / sin(moonRadius);
        float bulge = sqrt(max(1.0 - dot(across, across), 0.0));
        float3 b = (across - moon * bulge) * moonFrame;
        float3 surface = 6.5 * moonColor * rock(b, moonLight * moonFrame, bulge, 0.55) + groundAt(b) * float3(0.020, 0.029, 0.047) * (0.4 + 0.6 * bulge);
        // L'air éclairé est devant la Lune : sa part sombre prend la couleur du ciel.
        color += surface * disc;
    }

    if (altitude < 0.17 && land > 0.0) {
        float turn = fract(atan(d.x, d.y) / (2.0 * PI)) * 4096.0;
        float3 height = relief.eval(float2(turn, 0.5)).rgb;
        float3 slope = (relief.eval(float2(turn + 0.7, 0.5)).rgb - relief.eval(float2(turn - 0.7, 0.5)).rgb) * 4096.0 / (1.4 * 2.0 * PI);
        float3 cover = clamp((height - altitude) / (pixel * sqrt(1.0 + slope * slope)) + 0.5, 0.0, 1.0) * land;
        float3 haze = min(skyLight(heading, 0.09), 1.2) * mix(0.55, 1.0, day);
        float3 rock = mix(float3(0.0008, 0.0016, 0.0050), float3(0.022, 0.038, 0.036), day);
        // Brume : plus dense au loin et au pied de chaque plan.
        float3 mist = exp(-max(altitude, 0.0) / float3(0.045, 0.026, 0.014));
        float3 veil = float3(0.46, 0.20, 0.04) + mist * float3(0.30, 0.22, 0.05);
        color = mix(color, mix(rock, haze, veil.x), cover.x);
        color = mix(color, mix(rock, haze, veil.y), cover.y);
        float below = clamp(-altitude / 0.5, 0.0, 1.0);
        float3 ground = mix(mix(rock, haze, veil.z * exp(min(altitude, 0.0) * 9.0)), rock * 0.55, below);
        color = mix(color, ground + 0.10 * float3(0.03, 0.05, 0.11) * below * (1.0 - day), cover.z);
    }

    // Une crête fine et dorée, dans une lueur bleue plus large.
    color = color * (1.0 + 1.2 * ring) + float3(0.007, 0.015, 0.052) * ring + float3(0.85, 0.52, 0.22) * fine + float3(0.050, 0.026, 0.010) * ring * ring * ring;

    color = pow(1.0 - exp(-color), float3(1.0 / 2.2));
    float grain = fract(52.9829189 * fract(dot(p, float2(0.06711056, 0.00583715)))) - 0.5;
    if (red > 0.0) {
        color = float3(dot(color, float3(0.30, 0.50, 0.20)), 0.0, 0.0);
        color.r = color.r * 0.42 + grain / 255.0;
        return half4(half(max(color.r, 0.0)), 0.0, 0.0, 1.0);
    }
    return half4(half3(color + grain / 255.0), 1.0);
}
"""
