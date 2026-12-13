#version 330
#extension GL_ARB_separate_shader_objects : require

#if @WORLD@
#include <minecraft:fog.glsl>
#include <minecraft:sample_lightmap.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:globals.glsl>

@CANVAS@
layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
#if @WORLD@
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

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    texCoord0 = UV0;

#if @WORLD@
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
#endif
}
