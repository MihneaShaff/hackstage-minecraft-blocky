"""Compiles and links our core shader overrides on the local GPU, in every variant the game builds, before they go
into the server pack. One broken core shader makes clients drop the whole server pack.

Needs: pip install moderngl (an OpenGL 3.3 driver), and the vanilla shader includes of the target version,
extracted from the client jar (assets/minecraft/shaders/include/). They are Mojang's files: keep them out of the repo.

    python tools/validate_shaders.py <vanilla shaders dir> <our overlay shaders/core dir> [<shader name> ...]

Each variant must compile, or fail exactly as the vanilla shader does in that variant (passes that rely on defines
only the game injects). Prints OK / SAME / FAIL; exits 1 on any FAIL.

Example:
    python tools/validate_shaders.py %TEMP%/mc264shaders resourcepack/nibiru_fx_glow_104/assets/minecraft/shaders/core item
"""
import os
import re
import sys

import moderngl

INCLUDE = re.compile(r'^\s*#include\s*<(?:minecraft:)?([^>]+)>\s*$', re.M)
VARIANTS = [
    {},
    {"ALPHA_CUTOUT": "0.1"},
    {"GLINT": ""},
    {"GLINT": "", "GLINT_SPECIAL": ""},
    # Order-independent transparency passes (26.x): the game defines OIT plus the pass.
    {"OIT": "", "OIT_ACCUMULATE": ""},
    {"OIT": "", "OIT_ALPHA_ONLY": "", "OIT_TRANSMITTANCE": ""},
    {"OIT": "", "OIT_ALPHA_ONLY": "", "OIT_DEPTH_BOUNDS": ""},
    {"OIT": "", "OIT_ALPHA_ONLY": "", "OIT_ADDITIVE": ""},
    {"OIT": "", "OIT_ACCUMULATE": "", "ALPHA_CUTOUT": "0.1"},
]


def expand(source, include_dir, seen=None):
    seen = set() if seen is None else seen

    def repl(match):
        name = match.group(1)
        path = os.path.join(include_dir, name)
        if name in seen:
            return ""
        seen.add(name)
        with open(path, encoding="utf-8") as fh:
            return expand(fh.read(), include_dir, seen)

    return INCLUDE.sub(repl, source)


def with_defines(source, defines):
    lines = source.split("\n")
    # After #version and #extension lines, like the game does.
    at = 0
    for i, line in enumerate(lines):
        if line.startswith("#version") or line.startswith("#extension"):
            at = i + 1
    extra = ["#define %s %s" % (k, v) for k, v in defines.items()]
    return "\n".join(lines[:at] + extra + lines[at:])


def errors(ctx, vsh, fsh):
    """The driver's error kinds, without line numbers (ours and vanilla differ in length), or None if it links."""
    try:
        ctx.program(vertex_shader=vsh, fragment_shader=fsh).release()
        return None
    except Exception as e:  # moderngl raises its own Error with the driver log
        kinds = set()
        for line in str(e).splitlines():
            line = re.sub(r"\b\d+:\d+:", "", line).strip()
            if line.startswith("ERROR"):
                kinds.add(line)
        return kinds or {str(e).strip()[:200]}


def load(folder, name, include_dir):
    with open(os.path.join(folder, name + ".vsh"), encoding="utf-8") as fh:
        vsh = expand(fh.read(), include_dir)
    with open(os.path.join(folder, name + ".fsh"), encoding="utf-8") as fh:
        fsh = expand(fh.read(), include_dir)
    return vsh, fsh


def main():
    vanilla, ours = sys.argv[1], sys.argv[2]
    names = sys.argv[3:] or ["item"]
    include_dir = os.path.join(vanilla, "include")
    ctx = moderngl.create_standalone_context(require=330)
    print("GPU:", ctx.info["GL_RENDERER"], ctx.info["GL_VERSION"])
    failures = 0
    for name in names:
        vsh, fsh = load(ours, name, include_dir)
        vvsh, vfsh = load(os.path.join(vanilla, "core"), name, include_dir)
        for defines in VARIANTS:
            label = name + " " + (",".join(defines) or "(plain)")
            mine = errors(ctx, with_defines(vsh, defines), with_defines(fsh, defines))
            if mine is None:
                print("OK  ", label)
                continue
            # Some passes need defines only the game injects (OIT coefficient counts) or Vulkan-style GLSL a
            # desktop driver rejects. Those fail for vanilla too; only errors vanilla does not have count.
            base = errors(ctx, with_defines(vvsh, defines), with_defines(vfsh, defines)) or set()
            extra = mine - base
            if not extra:
                print("SAME", label, "(vanilla fails here too: the game supplies what is missing)")
            else:
                failures += 1
                print("FAIL", label)
                for line in sorted(extra):
                    print("    ", line)
    sys.exit(1 if failures else 0)

if __name__ == "__main__":
    main()
