#version 330
#extension GL_ARB_separate_shader_objects : require

#if @WORLD@
#include <minecraft:fog.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

@CANVAS@
uniform sampler2D Sampler0;

#if @WORLD@
layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 4) in vec2 nbPlace;
layout(location = 5) flat in vec4 nbState;
layout(location = 6) flat in vec4 nbQuad;
#endif

layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

vec4 calculateFinalColor(vec4 color) {
@FINAL@
    return color;
}

void main() {
#ifdef IS_GRAYSCALE
    vec4 texColor = texture(Sampler0, texCoord0).rrrr;
#else
    vec4 texColor = texture(Sampler0, texCoord0);
#endif
    vec4 color = texColor * vertexColor * ColorModulator;
#if @WORLD@
    int mode = int(nbState.z + 0.5) - 1;
    if (mode >= 0) {
        if (mode == NB_HOVER || mode == NB_PULSE) {
            // nbQuad.xy is a corner, no matter which: the quad lies on the side of it where this pixel is.
            vec2 side = vec2(nbPlace.x < nbQuad.x ? -1.0 : 0.0, nbPlace.y > nbQuad.y ? 0.0 : -1.0);
            vec2 low = nbQuad.xy + side * nbQuad.zw;
            vec2 inside = nbState.xy - low;
            if (any(lessThan(inside, vec2(0.0))) || any(greaterThanEqual(inside, nbQuad.zw))) discard;
        }
        if (mode == NB_GRAY) color.rgb = vec3(dot(color.rgb, vec3(0.3, 0.59, 0.11)) * 0.65 + 0.06);
        color.rgb += color.rgb * nbState.w;
    }
#endif

    if (color.a < 0.1) {
        discard;
    }

#ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
#else
#if @WORLD@
    if (mode >= 0) {
#ifdef OIT_ACCUMULATE
        fragColor = sampleColorForAccumulation(color);
#else
        fragColor = color;
#endif
        return;
    }
#endif
    fragColor = calculateFinalColor(color);
#endif
}
