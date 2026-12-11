#version 120

uniform sampler2D depth;
uniform mat4 inverseProjection;
uniform mat4 inverseView;
uniform vec4 viewport;

#include "headlight_cone.glsl"

// Intersect the finite, off-axis emitter cone before doing any shadow sampling.
vec2 beamInterval(Headlight light, vec3 eye, vec3 ray, float sceneDistance) {
    vec3 offset = eye - light.originRange.xyz;
    float z = dot(offset, light.directionRadius.xyz);
    float dz = dot(ray, light.directionRadius.xyz);
    float start = 0.0;
    float end = sceneDistance;
    if (abs(dz) < 0.000001) {
        if (z <= 0.0 || z >= light.originRange.w) return vec2(1.0, 0.0);
    } else {
        float t0 = -z / dz;
        float t1 = (light.originRange.w - z) / dz;
        start = max(start, min(t0, t1));
        end = min(end, max(t0, t1));
    }
    if (end <= start) return vec2(1.0, 0.0);
    vec2 shear = light.emitter.xy / light.originRange.w;
    vec2 xy = vec2(dot(offset, light.horizontal), dot(offset, light.vertical)) + shear * z;
    vec2 dxy = vec2(dot(ray, light.horizontal), dot(ray, light.vertical)) + shear * dz;
    float slope = light.directionRadius.w / light.originRange.w;
    float a = dot(dxy, dxy) - slope * slope * dz * dz;
    float b = 2.0 * (dot(xy, dxy) - slope * slope * z * dz);
    float c = dot(xy, xy) - slope * slope * z * z;
    if (abs(a) < 0.0000001) {
        if (abs(b) < 0.0000001) {
            if (c > 0.0) return vec2(1.0, 0.0);
        } else if (b > 0.0) end = min(end, -c / b);
        else start = max(start, -c / b);
    } else {
        float discriminant = b * b - 4.0 * a * c;
        if (discriminant <= 0.0) {
            if (a > 0.0) return vec2(1.0, 0.0);
        } else {
            float t0 = (-b - sqrt(discriminant)) / (2.0 * a);
            float t1 = (-b + sqrt(discriminant)) / (2.0 * a);
            float near = min(t0, t1);
            float far = max(t0, t1);
            if (a > 0.0) {
                start = max(start, near);
                end = min(end, far);
            } else if (start < near) end = min(end, near);
            else start = max(start, far);
        }
    }
    return vec2(start, end);
}

void main() {
    vec2 uv = (gl_FragCoord.xy - viewport.xy) / viewport.zw;
    vec4 eyeSurface = inverseProjection * vec4(uv * 2.0 - 1.0, texture2D(depth, uv).r * 2.0 - 1.0, 1.0);
    vec3 surface = (inverseView * vec4(eyeSurface.xyz / eyeSurface.w, 1.0)).xyz;
    vec3 eye = (inverseView * vec4(0.0, 0.0, 0.0, 1.0)).xyz;
    vec3 ray = normalize(surface - eye);
    float sceneDistance = length(surface - eye);
    float scattering = 0.0;
    float lensGlow = 0.0;
    Headlight light;
    for (int lamp = 0; lamp < lampCount; lamp++) {
        if (lamp == 0) light = readHeadlight(lamp);
        else if (light.emitter.w > 0.5) light = readHeadlight(lamp);
        else {
            // Area emitters on one lens share their direction and both basis vectors.
            float row = float(lamp) * 33.0;
            float metadataY = (row + 32.5) / (float(lampCount) * 33.0);
            light.originRange = texture2D(lamps, vec2(0.5 / 96.0, metadataY));
            light.emitter = texture2D(lamps, vec2(4.5 / 96.0, metadataY));
            light.row = row;
        }
        vec4 originRange = light.originRange;
        vec4 directionRadius = light.directionRadius;
        vec3 horizontal = light.horizontal;
        vec3 vertical = light.vertical;
        vec4 emitter = light.emitter;
        vec3 lensOrigin = originRange.xyz - horizontal * emitter.x - vertical * emitter.y;
        vec2 interval = beamInterval(light, eye, ray, sceneDistance);
        if (interval.y > interval.x) {
            int steps = int(clamp(ceil((interval.y - interval.x) * 4.0), 8.0, 16.0));
            float stride = (interval.y - interval.x) / float(steps);
            for (int step = 0; step < 16; step++) {
                if (step >= steps) break;
                vec3 point = eye + ray * (interval.x + (float(step) + 0.5) * stride);
                scattering += illumination(point, light) * emitter.z * stride * 0.035;
            }
        }
        // The emitting lens is bright only from its front and when no surface hides it.
        float facing = dot(ray, directionRadius.xyz);
        if (emitter.w > 0.5 && facing < -0.0001) {
            float distance = dot(lensOrigin - eye, directionRadius.xyz) / facing;
            if (distance > 0.0 && distance < sceneDistance + 0.005) {
                vec3 point = eye + ray * distance - lensOrigin;
                vec2 lens = vec2(dot(point, horizontal), dot(point, vertical));
                float core = 1.0 - smoothstep(0.40, 0.4375, max(abs(lens.x), abs(lens.y)));
                float halo = exp(-dot(lens, lens) * 5.0) * 0.025;
                lensGlow = max(lensGlow, max(core * 0.96, halo));
            }
        }
    }
    // Preserve the restrained default haze while allowing the configured brightness to scale it.
    float opacity = max(min(1.0 - exp(-scattering), 0.10 * brightness), min(lensGlow * brightness, 1.0));
    // Zero alpha keeps empty pixels transparent and allows early stencil rejection in the repair pass.
    if (opacity <= 0.0001) opacity = 0.0;
    gl_FragColor = vec4(vec3(1.0, 0.97, 0.80) * opacity, opacity);
}
