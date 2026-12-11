# Explosion patch 0019 — source-emitted upper dust

Scope: remove the added surface dust copy and oversized upper field tiles. Keep the
original CE ground wave/SHOCK front, sky cover, afterglow, lighting and core timing.

Implementation:
- Removed the loaded-terrain height queries and surface puff copy in RenderExplosionDust.
- Removed the extra composer RINGWALL particle; original CE/Torex visuals remain.
- Upper dust is emitted at the source at 48 puffs/tick. Individual deterministic
  trajectories have independent speed, height variation and fixed half-size 2.5–5.5 blocks.
- Positions are reconstructed from birth tick and velocity, not tiled around the camera.
  This avoids allocating tens of thousands of mutable Particle objects while still
  rendering each puff separately at its own world position.
- Up to 38400 emitted puffs per event, four nearest currently active dust events.
  View-distance culling/fade and batches of 512 bound rendering buffers. No growing lists.
- Newer puffs expire by the existing dust-stage end; they do not extend the whole
  storm by another full lifetime. Original 40-second air core and 100–200-block
  fire-to-grey transition are retained.

Checks performed (no jar build):
- Full stack 0001–0019 applies to pinned CE 60fea120 using a clean index.
- All three changed/new upstream classes parse with javalang.
- `PYTHONPATH=/tmp/vlib python tools/test-explosion-puffs.py`:
  20252 existing atmosphere assertions + 11023 motion/lifetime/structural assertions.
  Tests evaluate patched Java AST with javalang; they are not JVM compilation or graphics tests.

Required after an explicitly authorized build:
- Compare above/below: no added carpet of puffs at ground level; original CE front still present.
- Watch individual upper puffs from the side and above: outward motion, small fixed
  size, dense overlap near source, no camera-following cell pattern or kilometre-wide quads.
- Fly across the field, rotate the camera, move out of view distance and return:
  trajectories must remain stable, with no local regeneration around the observer.
- Core cooling and orange sky transitions unchanged. Original mushroom is not removed.
- Profile 1 and 4 simultaneous events, both billboard render paths and shaders.
  FPS and visual density are not established by the mathematical tests.
