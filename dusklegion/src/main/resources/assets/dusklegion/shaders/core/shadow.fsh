#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;
in float shading;
in float rim;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a < 0.1) {
        discard;
    }
    // the texture keeps only its light and dark, as a faint relief on smoke-black;
    // the vertex colour carries the palette (ash, or ember while a shadow forms)
    float lum = dot(tex.rgb, vec3(0.299, 0.587, 0.114));
    vec3 body = vertexColor.rgb * (0.30 + 0.90 * lum) * shading;

    // a violet edge-light that breathes slowly, and a few drifting embers in the dark
    float t = GameTime * 1200.0;
    float breath = 0.78 + 0.22 * sin(t * 2.0 + texCoord0.y * 40.0);
    vec3 edge = vec3(0.46, 0.30, 0.92) * rim * breath * 0.7;
    float speck = step(0.985, fract(sin(dot(floor(texCoord0 * 256.0), vec2(12.9898, 78.233)) + floor(t * 3.0)) * 43758.5453));
    vec3 glow = edge + vec3(0.9, 0.42, 0.12) * speck * (1.0 - lum) * 0.35;

    // the body takes the world's light (never quite black); the edge-light and embers are their own light, so a
    // legion still reads at night
    vec3 col = body * max(lightMapColor.rgb, vec3(0.5)) + glow;
    col = mix(overlayColor.rgb, col, overlayColor.a);
    vec4 color = vec4(col, tex.a * vertexColor.a) * ColorModulator;
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
