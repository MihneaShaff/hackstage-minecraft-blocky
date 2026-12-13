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
