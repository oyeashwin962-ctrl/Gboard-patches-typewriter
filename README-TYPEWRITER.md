# Gboard Patches — Typewriter Effect (fork)

This is a modified fork of [jasonwu1994/Gboard-patches](https://github.com/jasonwu1994/Gboard-patches)
(Morphe patches for Gboard), licensed under **GPL-3.0** — see `LICENSE` and `NOTICE`.
All original work and credit belong to jasonwu1994 and contributors.

## What this fork adds

**Typewriter Effect** patch:
- Typewriter key-press sound (4 clack variants, spacebar thock, enter clack + margin bell),
  synthesized by `tools/generate_typewriter_sounds.py` during the CI build.
- Typewriter-style key press animation (key dips and springs back; on canvas-drawn
  keyboards the whole keyboard surface dips slightly).
- Mic protection: touches on the top toolbar strip (mic button area) make no sound and
  no animation, so Gboard's voice-typing purple glow wave is untouched. An optional
  experimental mic-glow overlay toggle (default OFF) exists for builds missing the glow.
- Settings in Gboard Patches → Keyboard tools → Typewriter Effect
  (sound on/off, animation on/off, volume, mic glow toggle).

Target Gboard version: see `patches-list.json`
(18.8.3.1022711984-release-arm64-v8a at the time of writing).

## Build

GitHub Actions workflow **Build Typewriter patch bundle**
(`.github/workflows/build-typewriter.yml`) builds `patches/build/libs/*.mpp`
and uploads it as a workflow artifact. It can also be run manually
(Actions → Build Typewriter patch bundle → Run workflow).

## Warning

A keyboard sees everything you type, including passwords. Only install patched
Gboard builds you trust. This fork's patch has not been tested on a real phone yet.

Crash fix (2027-01-01): runtime is fully defensive; sounds load by resource name; any failure disables the effect instead of crashing the keyboard.

<!-- build retrigger: maven 429 -->
