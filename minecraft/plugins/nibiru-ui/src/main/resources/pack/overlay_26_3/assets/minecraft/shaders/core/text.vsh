#version 330
#extension GL_ARB_separate_shader_objects : require

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
#include <minecraft:fog.glsl>
#include <minecraft:sample_lightmap.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:globals.glsl>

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

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
layout(location = 3) in ivec2 UV2;

uniform sampler2D Sampler2;
layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 4) out vec2 nbPlace;              // canvas position
layout(location = 5) flat out vec4 nbState;         // mouse position, mode + 1 (0 = not ours), brightness
layout(location = 6) flat out vec4 nbQuad;          // one corner of the quad, size of the quad (only the hover modes)
#endif

layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;

// NEBUNIRU top-left HUD (NibiruEvents PointsHud, docs/HUD.md). Each line is the name of a boss bar, built with
// zero width so the game starts it exactly in the middle of the screen. Its glyphs carry HUD colours (every channel
// 3 modulo 8, never a named colour) and no shadow; here they move from the middle to the top left corner.
const float NB_HUD_LEFT = 4.0;      // GUI px from the left edge
const float NB_HUD_TOP = 4.0;       // GUI px further down than the boss bar row (the plate starts at the row's y 0)
const float NB_HUD_TIGHTEN = 4.0;   // each further row moves up this much: boss bar rows are 19 px apart, HUD lines 15
const float NB_HUD_ROWS = 6.0;      // HUD lines in the first rows of boss bars only

bool nb_hud(vec4 color) {
    ivec4 c = ivec4(round(color * 255.0));
    return c.a == 255 && (c.r & 7) == 3 && (c.g & 7) == 3 && (c.b & 7) == 3;
}

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    texCoord0 = UV0;

#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = Color * sample_lightmap(Sampler2, UV2);
    nbPlace = vec2(0.0);
    nbState = vec4(0.0);
    nbQuad = vec4(0.0);

    if (nb_marked(Color)) {
        int param = (UV2.x >> 4) & 15, mode = (UV2.y >> 4) & 15;
        vec3 at = (ModelViewMat * vec4(Position, 1.0)).xyz;
        vec2 mouse = nb_cursor(ModelViewMat);
        float seconds = GameTime * 1200.0;
        bool shown = true;
        if (mode == NB_CURSOR) at.xy += mouse;
        if (mode == NB_FLOAT) at.y += floor(2.5 * sin(seconds * 1.6 + float(param)) + 0.5);
        if (mode == NB_PARALLAX) at.xy -= floor(mouse / NB_CANVAS * 2.0 * float(param) + 0.5);
        if (mode == NB_DRIFT) {
            // The same shift for every corner, so it must not depend on `at`. Whole window pixels, or the art would shimmer.
            float zoom = nb_zoom(ScreenSize), lane = float(param & 7), way = ScreenSize.x / zoom + 130.0;
            float gone = fract(seconds * (5.0 + 2.5 * mod(lane, 3.0)) / way + lane * 0.3819) - 0.5;
            at.x += floor(((param & 8) != 0 ? -gone : gone) * way * zoom + 0.5) / zoom;
        }
        if (mode == NB_FRAME) shown = int(seconds * float(2 + 2 * (param >> 2))) % 4 == (param & 3);
        if (mode == NB_BLINK) shown = fract(seconds * 0.8 + float(param) / 8.0) < 0.6;

        // Never ask which corner this is through gl_VertexIndex: the quads share one buffer with everything else in view,
        // so the index of a quad's first corner is any number, not a multiple of 4.
        vec2 screen = at.xy * nb_zoom(ScreenSize) * 2.0 / ScreenSize;
        if (mode == NB_COVER) screen = sign(at.xy) * 1.001;     // the server centres these on the canvas
        // In front of everything in the world, in the order the server gave (z = -1 is the front, -400 the back).
        float z = -0.0502 - 0.00002 * clamp(-at.z, 0.0, 450.0);
        gl_Position = shown ? vec4(screen, (ProjMat[2][2] * z + ProjMat[3][2]) / -z, 1.0) : vec4(2.0, 2.0, 2.0, 1.0);
        bool hover = mode == NB_HOVER || mode == NB_PULSE;
        vertexColor = vec4(hover ? vec3(1.0) : Color.rgb, 1.0);
        nbPlace = at.xy;
        nbQuad = vec4(at.xy, Color.rg * 255.0);                 // the server writes the size into the text colour
        nbState = vec4(mouse, float(mode + 1), mode == NB_PULSE ? 0.12 + 0.12 * sin(seconds * 7.0) : 0.0);
    }
#else
    vertexColor = Color;
    // GUI only (orthographic projection). Boss bar row n has its name at y 3 + 19n and the plate of a HUD line from
    // y 19n to 19n + 13; the lines go to the left edge and stack 15 px apart (13 px plate + 2 px gap): dy = 4 - 4n.
    if (ProjMat[2][3] == 0.0 && nb_hud(Color)) {
        vec4 gui = ModelViewMat * vec4(Position, 1.0);
        float middle = floor(ceil(2.0 / ProjMat[0][0] - 0.01) * 0.5);   // the game's guiScaledWidth / 2
        float row = floor(gui.y / 19.0);
        if (row >= 0.0 && row < NB_HUD_ROWS && gui.x >= middle - 0.5) {
            gl_Position.xy += vec2(NB_HUD_LEFT - middle, NB_HUD_TOP - NB_HUD_TIGHTEN * row)
                    * vec2(ProjMat[0][0], ProjMat[1][1]) * gl_Position.w;
        }
    }
#endif
}
