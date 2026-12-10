#version 120

uniform sampler2D volume;
uniform sampler2D depth;
uniform mat4 inverseProjection;
uniform vec4 viewport;
uniform vec2 volumeSize;
uniform float volumeFarDepth;

float readDepth(vec2 uv) {
    // Geometry behind every light volume cannot occlude the beam in front of it.
    return min(texture2D(depth, uv).r, volumeFarDepth);
}

void main() {
    vec2 uv = (gl_FragCoord.xy - viewport.xy) / viewport.zw;
    float centerDepth = readDepth(uv);
    vec4 eye = inverseProjection * vec4(0.0, 0.0, centerDepth * 2.0 - 1.0, 1.0);
    float tolerance = max(0.05, abs(eye.z / eye.w) * 0.005);
    // Convert the world-space tolerance once, avoiding four additional depth reconstructions.
    float derivative = abs(2.0 * (inverseProjection[2].z * inverseProjection[3].w
        - inverseProjection[2].w * inverseProjection[3].z));
    float depthTolerance = tolerance * eye.w * eye.w / derivative;
    vec2 grid = uv * volumeSize - 0.5;
    vec2 base = clamp(floor(grid), vec2(0.0), max(volumeSize - 2.0, vec2(0.0)));
    vec2 fraction = clamp(grid - base, vec2(0.0), vec2(1.0));
    vec2 p00 = (clamp(base, vec2(0.0), volumeSize - 1.0) + 0.5) / volumeSize;
    vec2 p10 = (clamp(base + vec2(1.0, 0.0), vec2(0.0), volumeSize - 1.0) + 0.5) / volumeSize;
    vec2 p01 = (clamp(base + vec2(0.0, 1.0), vec2(0.0), volumeSize - 1.0) + 0.5) / volumeSize;
    vec2 p11 = (clamp(base + vec2(1.0), vec2(0.0), volumeSize - 1.0) + 0.5) / volumeSize;
    vec4 depths = vec4(readDepth(p00), readDepth(p10), readDepth(p01), readDepth(p11));
    vec4 valid = step(abs(depths - centerDepth), vec4(depthTolerance));
    if (all(greaterThan(valid, vec4(0.5)))) {
        gl_FragColor = texture2D(volume, uv);
        return;
    }
    // Compare against the surface plane, including the nearest depth texel's actual pixel center.
    vec4 dx = floor(vec4(p00.x, p10.x, p01.x, p11.x) * viewport.z) + 0.5 - uv.x * viewport.z;
    vec4 dy = floor(vec4(p00.y, p10.y, p01.y, p11.y) * viewport.w) + 0.5 - uv.y * viewport.w;
    float slopeX = (depths.y - depths.x) / max(dx.y - dx.x, 1.0);
    float slopeY = (depths.z - depths.x) / max(dy.z - dy.x, 1.0);
    float expectedDepth = depths.x - slopeX * dx.x - slopeY * dy.x;
    float planeError = abs(depths.w - depths.y - depths.z + depths.x);
    if (planeError <= depthTolerance && abs(expectedDepth - centerDepth) <= depthTolerance) {
        gl_FragColor = texture2D(volume, uv);
        return;
    }
    vec2 texel = 1.0 / viewport.zw;
    vec2 forward = vec2(readDepth(uv + vec2(texel.x, 0.0)),
        readDepth(uv + vec2(0.0, texel.y))) - centerDepth;
    vec2 backward = centerDepth - vec2(readDepth(uv - vec2(texel.x, 0.0)),
        readDepth(uv - vec2(0.0, texel.y)));
    // Mixed surfaces need the receiver's own slope, limited to keep silhouettes sharp.
    vec2 gradient = 0.5 * (sign(forward) + sign(backward)) * min(abs(forward), abs(backward));
    if (uv.x < texel.x) gradient.x = forward.x;
    else if (uv.x > 1.0 - texel.x) gradient.x = backward.x;
    if (uv.y < texel.y) gradient.y = forward.y;
    else if (uv.y > 1.0 - texel.y) gradient.y = backward.y;
    valid = step(abs(depths - (centerDepth + gradient.x * dx + gradient.y * dy)), vec4(depthTolerance));
    // At a foreground edge, exclude every sample belonging to a different surface.
    vec4 weights = vec4((1.0 - fraction.x) * (1.0 - fraction.y), fraction.x * (1.0 - fraction.y),
        (1.0 - fraction.x) * fraction.y, fraction.x * fraction.y) * valid;
    float total = dot(weights, vec4(1.0));
    if (total <= 0.0001) discard;
    gl_FragColor = (texture2D(volume, p00) * weights.x + texture2D(volume, p10) * weights.y
        + texture2D(volume, p01) * weights.z + texture2D(volume, p11) * weights.w) / total;
}
