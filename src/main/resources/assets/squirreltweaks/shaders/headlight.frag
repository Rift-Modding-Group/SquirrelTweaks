#version 120

uniform sampler2D material;
uniform sampler2D lightmap;
uniform bool textured;
uniform bool lightmapped;
uniform int fogMode;
uniform bool radialFog;
uniform vec3 headlightMinimum;
uniform vec3 headlightMaximum;
varying vec3 worldPosition;
varying vec3 eyePosition;
varying vec2 materialUV;
varying vec2 lightUV;
varying vec4 tint;

#include "headlight_cone.glsl"
#include "ship_water.glsl"

void main() {
    if (textured) clipShipFluids(materialUV, eyePosition);
    vec4 color = tint;
    if (textured) color *= texture2D(material, materialUV);
    if (lightmapped) {
        float blockLight = applyShipLights(eyePosition, lightUV).x;
        float lensLight = 0.0;
        if (all(greaterThanEqual(worldPosition, headlightMinimum))
                && all(lessThanEqual(worldPosition, headlightMaximum))) {
            for (int i = 0; i < lampCount; i++) {
                if (blockLight >= 248.0 / 256.0) break;
                Headlight light = readHeadlight(i);
                vec4 emitter = light.emitter;
                if (lensLight < 1.0) lensLight += illumination(worldPosition, light) * emitter.z;
                if (emitter.w > 0.5) {
                    blockLight = max(blockLight, (min(lensLight, 1.0) * 240.0 + 8.0) / 256.0);
                    lensLight = 0.0;
                    if (blockLight >= 248.0 / 256.0) break;
                }
            }
        }
        // Use Minecraft's actual lightmap: texture color, AO, sky light and gamma stay vanilla.
        color.rgb *= texture2D(lightmap, vec2(blockLight, lightUV.y)).rgb;
    }
    float fog = 1.0;
    float fogDistance = abs(eyePosition.z);
    if (radialFog) fogDistance = length(eyePosition);
    if (fogMode == 9729) {
        fog = (gl_Fog.end - fogDistance) * gl_Fog.scale;
    } else if (fogMode == 2048) {
        fog = exp(-gl_Fog.density * fogDistance);
    } else if (fogMode == 2049) {
        float distance = gl_Fog.density * fogDistance;
        fog = exp(-distance * distance);
    }
    color.rgb = mix(gl_Fog.color.rgb, color.rgb, clamp(fog, 0.0, 1.0));
    gl_FragColor = color;
}
