uniform sampler2D lamps;
uniform int lampCount;
uniform float brightness;

struct Headlight {
    vec4 originRange;
    vec4 directionRadius;
    vec3 horizontal;
    vec3 vertical;
    vec4 emitter;
    float row;
};

Headlight readHeadlight(int index) {
    float height = float(lampCount) * 33.0;
    float row = float(index) * 33.0;
    float metadataY = (row + 32.5) / height;
    return Headlight(
        texture2D(lamps, vec2(0.5 / 96.0, metadataY)),
        texture2D(lamps, vec2(1.5 / 96.0, metadataY)),
        texture2D(lamps, vec2(2.5 / 96.0, metadataY)).xyz,
        texture2D(lamps, vec2(3.5 / 96.0, metadataY)).xyz,
        texture2D(lamps, vec2(4.5 / 96.0, metadataY)), row);
}

float illumination(vec3 point, Headlight light) {
    vec4 originRange = light.originRange;
    vec4 directionRadius = light.directionRadius;
    vec3 horizontal = light.horizontal;
    vec3 vertical = light.vertical;
    vec4 emitter = light.emitter;
    float height = float(lampCount) * 33.0;
    float row = light.row;
    vec3 delta = point - originRange.xyz;
    float along = dot(delta, directionRadius.xyz);
    if (along <= 0.0 || along >= originRange.w) return 0.0;
    vec2 projected = (vec2(dot(delta, horizontal), dot(delta, vertical)) * originRange.w / along + emitter.xy)
        / directionRadius.w;
    float edge = 1.0 - smoothstep(0.65, 1.0, length(projected));
    if (edge <= 0.0) return 0.0;
    vec2 uv = projected * 0.5 + 0.5;
    vec2 base = floor(uv * 32.0 - 0.5);
    vec3 receiver = vec3(dot(delta, horizontal), dot(delta, vertical), along);
    // The metadata row bounds every possible blocker in this 2x2 sample's region.
    vec2 region = clamp(floor(uv * 8.0), vec2(0.0), vec2(7.0));
    float regionX = 5.5 + region.x + region.y * 8.0;
    vec4 summary = texture2D(lamps, vec2(regionX / 96.0, (row + 32.5) / height));
    if (summary.a > 1.5) {
        if (along - 0.005 > summary.g) return 0.0;
    } else if (along >= summary.r - 0.005) {
        bool checkFaces = true;
        if (summary.a < -0.5) {
            vec2 planeUV = vec2((summary.g * 3.0 + 0.5) / 96.0, (row + summary.b + 0.5) / height);
            vec3 normal = texture2D(lamps, planeUV).gba;
            vec3 center = texture2D(lamps, planeUV + vec2(1.0 / 96.0, 0.0)).xyz;
            checkFaces = dot(normal, receiver - center) < -0.005;
        }
        if (checkFaces) {
            int sampleSize = 2;
            if (summary.a > 0.5) {
                base = summary.gb;
                sampleSize = 1;
            }
            for (int y = 0; y < 2; y++) {
                if (y >= sampleSize) break;
                for (int x = 0; x < 2; x++) {
                    if (x >= sampleSize) break;
                    vec2 cell = clamp(base + vec2(float(x), float(y)), vec2(0.0), vec2(31.0));
                    vec2 atlasUV = vec2((cell.x * 3.0 + 0.5) / 96.0, (row + cell.y + 0.5) / height);
                    vec4 blocker = texture2D(lamps, atlasUV);
                    float visible = step(along - 0.005, blocker.r);
                    if (dot(blocker.gba, blocker.gba) > 0.5) {
                        vec4 face = texture2D(lamps, atlasUV + vec2(1.0 / 96.0, 0.0));
                        // A neighboring shadow texel can only occlude a ray that crosses its finite face.
                        visible = 1.0;
                        float denominator = dot(blocker.gba, receiver);
                        float signedDistance = dot(blocker.gba, receiver - face.xyz);
                        if (signedDistance < -0.005 && denominator < -0.00001) {
                            vec4 tangent = texture2D(lamps, atlasUV + vec2(2.0 / 96.0, 0.0));
                            vec3 intersection = receiver * (dot(blocker.gba, face.xyz) / denominator);
                            vec3 offset = intersection - face.xyz;
                            vec3 bitangent = cross(blocker.gba, tangent.xyz);
                            if (abs(dot(offset, tangent.xyz)) <= face.w + 0.0001
                                && abs(dot(offset, bitangent)) <= tangent.w + 0.0001) visible = 0.0;
                        }
                    }
                    // These faces are candidates for the same ray; a confirmed hit cannot be averaged with empty space.
                    if (visible < 0.5) return 0.0;
                }
            }
        }
    }
    float endFade = 1.0 - smoothstep(originRange.w * 0.8, originRange.w, along);
    return brightness * edge * endFade / (1.0 + dot(delta, delta) * 0.035);
}

