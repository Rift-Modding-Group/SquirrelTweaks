#version 120

uniform mat4 inverseView;
uniform bool lit;
varying vec3 worldPosition;
varying vec3 eyePosition;
varying vec2 materialUV;
varying vec2 lightUV;
varying vec4 tint;

#include "ship_water.glsl"
void main() {
    vec4 eye = gl_ModelViewMatrix * gl_Vertex;
    // Match vanilla's clip-space transform so underwater replay passes pass the same depth test.
    gl_Position = ftransform();
    worldPosition = (inverseView * eye).xyz;
    eyePosition = eye.xyz;
    prepareShipWater(eyePosition);
    materialUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lightUV = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    tint = gl_Color;
    if (lit) {
        vec3 normal = normalize(gl_NormalMatrix * gl_Normal);
        vec3 diffuse = gl_LightModel.ambient.rgb;
        diffuse += gl_LightSource[0].diffuse.rgb * max(0.0, dot(normal, normalize(gl_LightSource[0].position.xyz)));
        diffuse += gl_LightSource[1].diffuse.rgb * max(0.0, dot(normal, normalize(gl_LightSource[1].position.xyz)));
        tint.rgb = clamp(tint.rgb * diffuse, 0.0, 1.0);
    }
}
