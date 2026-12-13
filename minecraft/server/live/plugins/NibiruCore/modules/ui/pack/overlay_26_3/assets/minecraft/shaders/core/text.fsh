#version 330
#extension GL_ARB_separate_shader_objects : require

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

// NEBUNIRU canvas: text displays that the server marks are drawn flat on the screen, like a menu.
// Marker: text opacity 253. The block light of the display is a parameter, its sky light the mode.
// One font pixel = one canvas unit, the canvas is 480 x 270 with (0,0) in the middle and y up.
#define NB_PLAIN 0
#define NB_COVER 1      // stretched over the whole window, also outside the canvas; must be centred on the canvas
#define NB_CURSOR 2     // moves with the mouse
#define NB_HOVER 3      // only drawn while the mouse is inside its own rectangle; red = its width, green = its height, no tint
#define NB_PULSE 4      // NB_HOVER with a breathing glow
#define NB_FLOAT 5      // slowly up and down, param = phase
#define NB_PARALLAX 6   // moves against the mouse, param = strength
#define NB_FRAME 7      // one of 4 pictures in turn, param = picture + 4 * speed
#define NB_BLINK 8      // on and off, param = phase
#define NB_GRAY 9       // without colour and darker: something you can't have yet
#define NB_DRIFT 10     // crosses the whole window and comes back in on the other side, param = start (0-7) + 8 for leftwards

const vec2 NB_CANVAS = vec2(480.0, 270.0);
const vec2 NB_REACH = vec2(24.0, 13.5);     // degrees of head movement from the middle to the edge

bool nb_marked(vec4 color) {
    return abs(color.a * 255.0 - 253.0) < 0.25;
}

/** The head rotation is the mouse: yaw 0, pitch 0 is the middle of the canvas. */
vec2 nb_cursor(mat4 view) {
    vec3 f = -vec3(view[0][2], view[1][2], view[2][2]);
    vec2 turn = degrees(vec2(atan(-f.x, f.z), asin(clamp(f.y, -1.0, 1.0))));
    return clamp(turn / NB_REACH, -1.0, 1.0) * NB_CANVAS * 0.5;
}

/** Window pixels per canvas unit: whole numbers keep the pixels square, unless that wastes too much room. */
float nb_zoom(vec2 window) {
    float fit = min(window.x / NB_CANVAS.x, window.y / NB_CANVAS.y);
    float whole = floor(fit + 0.001);
    return whole >= 1.0 && whole / fit > 0.85 ? whole : fit;
}

uniform sampler2D Sampler0;

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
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
#ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
#endif
#if !defined(IS_SEE_THROUGH) && !defined(IS_GUI)
#ifdef OIT_ACCUMULATE
    vec4 fogColor = vec4(FogColor.rgb * color.a, FogColor.a);
#else
    vec4 fogColor = FogColor;
#endif
    color = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, fogColor);
#endif
    return color;
}

void main() {
#ifdef IS_GRAYSCALE
    vec4 texColor = texture(Sampler0, texCoord0).rrrr;
#else
    vec4 texColor = texture(Sampler0, texCoord0);
#endif
    vec4 color = texColor * vertexColor * ColorModulator;
#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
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
#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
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
