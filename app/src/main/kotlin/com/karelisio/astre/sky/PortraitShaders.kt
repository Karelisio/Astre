package com.karelisio.astre.sky

import org.intellij.lang.annotations.Language

// Portraits des astres, pixel par pixel. Repère de l'observateur : x vers la droite, y vers le haut, z vers l'œil.
// Couleurs linéaires jusqu'à la dernière étape, puis prémultipliées : un portrait se pose sur n'importe quel fond sombre.

@Language("AGSL")
internal const val NOISE = """
const float PI = 3.14159265;

float hash(float3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float noise(float3 p) {
    float3 i = floor(p);
    float3 f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    float4 a = mix(
        float4(hash(i), hash(i + float3(0, 1, 0)), hash(i + float3(0, 0, 1)), hash(i + float3(0, 1, 1))),
        float4(hash(i + float3(1, 0, 0)), hash(i + float3(1, 1, 0)), hash(i + float3(1, 0, 1)), hash(i + float3(1, 1, 1))), f.x);
    float2 b = mix(a.xz, a.yw, f.y);
    return mix(b.x, b.y, f.z);
}
"""

/** Sol d'un astre rocheux, d'après sa carte : `b` et `sunward` dans le repère du globe, `eye` : 1 au centre du disque, 0 au bord. */
@Language("AGSL")
internal const val ROCK = """
uniform shader ground;       // équirectangulaire, méridien d'origine au milieu, est à droite
uniform float2 groundSize;

float3 groundAt(float3 b) {
    return ground.eval(float2(fract(atan(b.y, b.x) / (2.0 * PI) + 0.5) * groundSize.x, (0.5 - asin(clamp(b.z, -1.0, 1.0)) / PI) * groundSize.y)).rgb;
}

float3 rock(float3 b, float3 sunward, float eye, float bumps) {
    float3 color = groundAt(b);
    // Les crêtes sont plus claires que les creux : leur pente, tirée de la carte, accroche la lumière rasante.
    float3 east = normalize(cross(float3(0.0, 0.0, 1.0), b) + 1e-5);
    float3 north = cross(b, east);
    float s = 6.5 / groundSize.x;
    float2 slope = float2(dot(groundAt(normalize(b + s * east)) - groundAt(normalize(b - s * east)), float3(0.33)),
        dot(groundAt(normalize(b + s * north)) - groundAt(normalize(b - s * north)), float3(0.33)));
    float sun = dot(b, sunward);
    float rough = dot(normalize(b - bumps * (slope.x * east + slope.y * north)), sunward);
    // Un sol poudreux renvoie la lumière vers sa source : une pleine lune paraît plate, sans bord assombri.
    float glow = max(rough, 0.0) / (max(rough, 0.0) + max(eye, 0.0) + 0.08) * 2.0;
    return pow(color, float3(2.2)) * glow * smoothstep(-0.05, 0.12, sun);
}
"""

private const val VIEW = """
uniform float2 center;
uniform float radius;        // rayon du globe à l'équateur
uniform float reach;         // au-delà de cette distance du centre, plus rien
uniform float seconds;
uniform float red;           // 1 : nuit rouge

float bell(float x) { return exp(-x * x); }

float2 place(float2 p) { return float2(p.x - center.x, center.y - p.y) / radius; }

// `cover` : part du pixel cachée par l'astre ; le reste, lueurs comprises, laisse voir le fond.
half4 finish(float3 color, float cover, float2 p) {
    color = pow(1.0 - exp(-max(color, 0.0)), float3(1.0 / 2.2));
    color += (fract(52.9829189 * fract(dot(p, float2(0.06711056, 0.00583715)))) - 0.5) / 255.0 * cover;
    float alpha = clamp(max(cover, max(color.r, max(color.g, color.b))), 0.0, 1.0);
    if (red > 0.0) color = float3(0.88 * dot(color, float3(0.32, 0.50, 0.18)), 0.0, 0.0);
    return half4(half3(clamp(color, 0.0, alpha)), half(alpha));
}
"""

private const val POSE = """
uniform float3x3 toGlobe;    // par lignes : se multiplie à gauche
uniform float3 light;        // de l'astre vers le Soleil
"""

/** Lune, Mercure, Mars. */
@Language("AGSL")
internal const val ROCK_SHADER = NOISE + VIEW + POSE + ROCK + """
uniform float bumps;
uniform float gain;
uniform float ash;           // lumière cendrée
uniform float3 air;          // voile de l'atmosphère, au bord

half4 main(float2 p) {
    float2 q = place(p);
    float r = length(q);
    float cover = clamp((1.0 - r) * radius + 0.5, 0.0, 1.0);
    if (cover <= 0.0 && r > 1.1) return half4(0.0);
    float3 n = r < 1.0 ? float3(q, sqrt(1.0 - r * r)) : float3(q / r, 0.0);
    float3 b = n * toGlobe;
    float3 color = gain * rock(b, light * toGlobe, n.z, bumps);
    color += pow(groundAt(b), float3(2.0)) * float3(0.55, 0.75, 1.15) * ash * (0.35 + 0.65 * n.z);
    float day = smoothstep(-0.15, 0.4, dot(n, light));
    color += air * pow(1.0 - n.z, 2.5) * day;
    float3 haze = air * exp(-(r - 1.0) * 75.0) * smoothstep(1.06, 1.0, r) * day * (1.0 - cover);
    // Le ciel transparaît un peu dans la nuit de l'astre : pas de trou noir.
    return finish(color * cover + haze, cover * mix(0.62, 1.0, smoothstep(-0.02, 0.10, dot(n, light))), p);
}
"""

/** Vénus et les géantes : des nuages rangés par latitude, autour d'un globe aplati, avec ou sans anneaux. */
@Language("AGSL")
internal const val CLOUD_SHADER = NOISE + VIEW + POSE + """
uniform shader bands;        // couleurs du pôle sud au pôle nord, sur 256 cases
uniform shader rings;        // de 1,2 à 2,3 rayons, sur 512 cases, opacité comprise
uniform float polar;         // rayon aux pôles
uniform float churn;         // remous
uniform float spot;          // Grande Tache rouge
uniform float veil;          // chevrons de Vénus
uniform float ringed;

float2 rotate2(float2 v, float a) { return float2(v.x * cos(a) - v.y * sin(a), v.x * sin(a) + v.y * cos(a)); }

float swirl(float3 p) { return noise(p) + 0.5 * noise(p * 2.13 + 9.0) + 0.25 * noise(p * 4.41 + 31.0) - 0.875; }

float3 clouds(float turn, float latitude) {
    float2 g = (float2(turn, latitude) - float2(0.34, -0.385)) / float2(0.225, 0.118);
    float away = length(g);
    // Chaque bande file à sa vitesse.
    float t = turn + seconds * 0.007 * (1.0 + 1.6 * cos(latitude * 11.0));
    float big = swirl(float3(t * 4.2, latitude * 21.0, seconds * 0.02));
    float fine = swirl(float3(t * 11.0 + big * 1.6, latitude * 52.0 + big * 2.0, seconds * 0.03 + 7.0));
    float y = latitude + churn * (0.021 * big + 0.019 * fine);
    if (spot > 0.0) {
        // Les courants contournent la tache ; derrière elle, à l'ouest, un sillage.
        y -= 0.075 * sign(g.y) * exp(-away * away * 0.55) * smoothstep(0.0, 0.5, abs(g.y));
        float wake = bell((latitude + 0.29) / 0.075) * smoothstep(0.1, -0.5, turn);
        y += 0.05 * wake * swirl(float3(t * 9.0, latitude * 20.0, seconds * 0.05));
    }
    y += veil * (0.30 * abs(sin(turn * 1.3 + 0.35)) + 0.16 * big) * sign(latitude) * cos(latitude);
    float3 color = pow(bands.eval(float2((y / PI + 0.5) * 256.0, 0.5)).rgb, float3(2.2));
    color *= 1.0 + churn * (0.36 * fine + 0.16 * big);
    if (spot > 0.0) {
        // Festons bleutés au nord de l'équateur.
        float hook = bell((latitude - 0.095) / 0.032) * smoothstep(0.0, 0.45, swirl(float3(t * 6.0 + latitude * 22.0, 3.0, seconds * 0.01)));
        color = mix(color, float3(0.27, 0.32, 0.40), 0.6 * hook);
        float curl = noise(float3(rotate2(g, 3.2 * away - seconds * 0.12) * float2(2.0, 3.4), 4.0));
        color = mix(color, float3(0.88, 0.80, 0.66), 0.85 * smoothstep(1.5, 1.08, away));
        color = mix(color, mix(float3(0.62, 0.17, 0.065), float3(0.78, 0.30, 0.14), curl) * (0.86 + 0.24 * smoothstep(0.1, 0.8, away)), smoothstep(1.06, 0.84, away));
    }
    return color;
}

half4 main(float2 p) {
    float2 q = place(p);
    if (length(q) > (ringed > 0.0 ? 2.35 : 1.15)) return half4(0.0);
    float3 squash = float3(1.0, 1.0, 1.0 / polar);
    float3 from = float3(q, 0.0) * toGlobe;
    float3 eye = float3(0.0, 0.0, 1.0) * toGlobe;
    float3 sunward = light * toGlobe;
    // Rencontre de la ligne de visée et du globe, dans un repère où il est rond.
    float3 o = from * squash;
    float3 d = eye * squash;
    float a = dot(d, d);
    float b = dot(o, d);
    float hit = b * b - a * (dot(o, o) - 1.0);
    float cover = clamp(hit / a * 0.5 * radius + 0.5, 0.0, 1.0);
    float along = (sqrt(max(hit, 0.0)) - b) / a;
    float3 color = float3(0.0);
    if (cover > 0.0) {
        float3 h = normalize(o + along * d);
        float3 n = normalize(h * squash);
        float turn = atan(h.y * eye.x - h.x * eye.y, h.x * eye.x + h.y * eye.y);
        float facing = max(dot(n, eye), 0.0);
        float sun = dot(n, sunward);
        color = clouds(turn, asin(clamp(h.z, -1.0, 1.0)));
        color *= 1.75 * smoothstep(-0.10, 0.75, sun) * (0.42 + 0.58 * pow(facing, 0.55));
        if (ringed > 0.0) {
            // Ombre des anneaux sur les nuages.
            float3 at = h * float3(1.0, 1.0, polar);
            float toPlane = -at.z / (abs(sunward.z) < 0.004 ? 0.004 : sunward.z);
            if (toPlane > 0.0) color *= 1.0 - 0.78 * rings.eval(float2((length(at.xy + toPlane * sunward.xy) - 1.2) / 1.1 * 512.0, 0.5)).a;
        } else {
            // Un liseré d'air, côté jour.
            color += float3(0.35, 0.42, 0.55) * 0.10 * pow(1.0 - facing, 3.0) * smoothstep(0.0, 0.5, sun);
        }
        color *= cover;
        cover *= mix(0.62, 1.0, smoothstep(-0.06, 0.12, sun));
    }
    if (ringed > 0.0) {
        float tilt = abs(eye.z) < 0.004 ? 0.004 : eye.z;
        float reachRing = -from.z / tilt;
        float3 at = from + reachRing * eye;
        half4 ring = rings.eval(float2((length(at.xy) - 1.2) / 1.1 * 512.0, 0.5));
        if (ring.a > 0.0 && (reachRing > along || cover < 1.0)) {
            // Ombre du globe sur les anneaux.
            float3 s = at * squash;
            float3 l = normalize(sunward * squash);
            float back = dot(s, l);
            float shade = back < 0.0 ? smoothstep(0.985, 1.02, length(s - back * l)) : 1.0;
            float3 ice = pow(ring.rgb / max(ring.a, 0.01), float3(2.2)) * 2.1 * mix(0.03, 1.0, shade);
            float over = ring.a * (reachRing > along ? 1.0 : 1.0 - cover);
            color = color * (1.0 - over) + ice * over;
            cover = cover + over * (1.0 - cover);
        }
    }
    return finish(color, cover, p);
}
"""

/** Le Soleil et les étoiles. */
@Language("AGSL")
internal const val STAR_SHADER = NOISE + VIEW + """
uniform float3 tint;
uniform float cells;         // finesse des bulles de gaz à la surface
uniform float contrast;
uniform float spots;
uniform float corona;

half4 main(float2 p) {
    float2 q = place(p);
    float r = length(q);
    float fade = smoothstep(reach / radius, 1.0, r);
    if (fade <= 0.0) return half4(0.0);
    float cover = clamp((1.0 - r) * radius + 0.5, 0.0, 1.0);
    float3 deep = pow(tint, float3(2.7));
    float3 warm = pow(tint, float3(1.5));
    float3 color = float3(0.0);
    if (cover > 0.0) {
        float z = sqrt(max(1.0 - r * r, 0.0));
        float turn = seconds * 0.025;
        float3 s = float3(q.x * cos(turn) + z * sin(turn), q.y, z * cos(turn) - q.x * sin(turn));
        float3 k = s * cells;
        float3 warp = float3(noise(k * 0.6 + 5.0), noise(k * 0.6 + 17.0), noise(k * 0.6 + 29.0)) * 1.8;
        // Bulles claires séparées par des sillons sombres.
        float a = abs(noise(k + warp + float3(0.0, 0.0, seconds * 0.09)) - 0.5);
        float b = abs(noise(k * 2.3 + warp + float3(seconds * 0.12, 0.0, 4.0)) - 0.5);
        float heat = smoothstep(0.0, 0.34, a) * 0.65 + smoothstep(0.0, 0.32, b) * 0.35;
        heat = mix(1.0, 0.35 + 0.95 * heat, contrast);
        float limb = 0.30 + 0.70 * pow(z, 0.7);
        if (spots > 0.0) {
            // Taches rares, en deux bandes de part et d'autre de l'équateur.
            float belt = bell((abs(s.y) - 0.32) / 0.13);
            float dark = (noise(s * 9.0 + 12.3) * 0.74 + noise(s * 23.0 + 3.1) * 0.26) * (0.64 + 0.33 * belt);
            heat *= 1.0 - 0.40 * smoothstep(0.700, 0.715, dark) - 0.50 * smoothstep(0.735, 0.75, dark);
            // Plages brillantes près du bord.
            heat += 0.5 * (1.0 - z) * smoothstep(0.58, 0.75, noise(s * 5.0 + 40.0));
        }
        float glow = heat * limb;
        color = mix(deep, mix(warm, float3(1.0), 0.18), smoothstep(0.25, 1.2, glow)) * (0.22 + 2.1 * glow * glow) * cover;
    }
    float beyond = max(r - 1.0, 0.0);
    float2 way = q / max(r, 1e-4);
    float rays = noise(float3(way * 3.1, seconds * 0.05)) * 0.6 + noise(float3(way * 8.0, seconds * 0.08 + 5.0)) * 0.4;
    float streams = mix(1.0, 0.35 + 1.5 * rays * rays, corona);
    float halo = 0.80 * exp(-beyond * 22.0) + 0.34 * exp(-beyond * 6.0) * streams + 0.13 * exp(-beyond * 2.2) * streams;
    color += mix(deep, warm, exp(-beyond * 6.0)) * halo * fade * fade * (1.0 - cover);
    return finish(color, cover, p);
}
"""
