# Explosion patch 0020 — fixed-orientation clumps and uniform sky background

- Dust clumps and the small air core use three intersecting world-axis texture planes.
  They no longer use ActiveRenderInfo camera-facing axes. Texture remains particle_base.png.
  This is a crossed-plane approximation, not volumetric smoke simulation; inspect silhouettes in-game.
- Three quads/puff require 512*12 vertices per bounded batch, not the previous 512*4.
- Emitted airborne dust is immediately near-black (.09 RGB). The separately rendered core stays fiery.
  The white expanding shock sphere is intentionally unchanged.
- Finite 90-block sky cube replaced with one clip-space background quad in the SKY pass only.
  This removes finite-cube clipping as a possible source of view-dependent dark patches.
  It is not an overlay on terrain/HUD; actual dust is still world-space geometry.
- Projection/modelview stacks, matrix mode, blend factors and relevant depth/alpha/texture states restored.
- Height gating, core duration, dust lifetimes, orange aftermath and original CE ground front retained.

Validation without a jar:
1. All 20 patches apply to pinned upstream through a clean index.
2. Both changed classes parse with javalang.
3. Existing 20252 atmosphere and 11023 motion assertions still pass (Java AST evaluation, not JVM).
4. tools/test-explosion-orientation.py applies the rendering patch chain, parses final sources,
   checks three centered fixed-axis planes, correct buffer capacity and sky matrix/clip structure.

Required runtime checks after authorized build: rotate/pitch through the full sky at render distances
2/4/8/16; inspect clumps from all sides/above/below; check smooth altitude transition and orange phase;
profile triple-quad cost with overlapping explosions; test shaders/OptiFine separately. Neither actual
OpenGL behavior nor the precise reported artifact can be confirmed without reproducing it in-game.

No jar build or merge authorized for this implementation turn. Keep PR draft; CI skipped to avoid jars.
