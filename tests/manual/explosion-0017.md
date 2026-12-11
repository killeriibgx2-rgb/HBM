# Explosion patch 0017 — validation

No mod jar has been built for this patch. Do not merge until the user authorizes a build:
`main` automatically builds patched HBM. The patch PR deliberately skips CI to avoid
also invoking the repository's automatic addon-jar build.

Automated checks performed:
- Patches 0001–0017 apply to pinned CE 60fea120, using a clean Git index.
- New Java classes and changed compatible classes parse with javalang.
  Modern syntax in three existing files is unsupported by that parser; the same
  failures occur in their base16 versions.
- 4113 assertions against the parsed `ExplosionVisualMath` AST: 30-block boundary,
  local front arrival, full coverage, fade, expiry, above-layer view, distant world
  coordinates, bounded [0, 1] result. AST interpretation is not Java compilation.
- `python tools/test-explosion-visuals.py` supplies the JVM equivalent of these
  timing checks. It requires `javac` and `java`; it could not run in this workspace.

Required in-game checks after an authorized build:
1. Ground burst on flat terrain, slope and mountain: original Torex SHOCK front
   follows loaded terrain; extra dust fills its wake. No second puff front for Torex.
2. White shell is hollow and full spherical (including below origin); 50 blocks/s,
   300 blocks at six seconds after the flash. Larger puffs must overlap at distance.
3. Both condensation circles continue horizontally beyond the near blast without
   being suppressed by the mushroom's opacity fade. Check instanced and fallback renderers.
4. Air clearance 29 / 30 blocks: only >=30 creates the atmospheric event. Airborne
   standard cloudlets expand horizontally, without a growing vertical stem.
5. Two players far apart: event reaches both; nearby darkness follows the front.
   Distant atmospheric spreading accelerates deliberately rather than waiting
   hours for a 50 blocks/s wave. Join during the event; refresh must not restart it.
6. Black cover blocks sun/moon/stars and restores over the final minute, expiring
   at 180 seconds. Fly at speed: no particle-distance edge. Fly above layer: recover sky.
7. Lamps/torches still illuminate. Check gamma, night vision, shaders and replacement
   world providers separately: sky-light integration uses CE's WorldProviderNTM.
8. Change dimension, disconnect, pause, detonate overlapping warheads: no stale
   cover, no lifetime reset, no leaking previous sky renderer.
9. Check with CE skyboxes disabled; transient cover should still install and restore.
10. Profile large/multiple bursts. Lists are bounded, cloud roof uses two draw calls,
    and distant ground visuals must never generate/load chunks.

Limits: active atmospheric events are session-local, not saved across server restarts;
custom dimension providers/shader packs need separate lighting compatibility tests.
