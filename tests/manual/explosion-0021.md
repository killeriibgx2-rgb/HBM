# Explosion patch 0021 — families and twilight aftermath

## Audited identities
- ru_ru.lang: tile.nuke_fstbmb.name = Жар-бомба.
- ModBlocks.nuke_fstbmb -> NukeBalefire -> TileEntityNukeBalefire -> statFacBale.
- Torex type 0 is the standard visual family; type 1 is the green Balefire family.
  Some custom/projectile effects also use type 1; preserve that upstream visual choice.
- N2 uses standard Torex despite a non-radiating explosion. Explicitly opt its visual entity
  out of atmospheric events without changing its explosion, radiation or cloud visuals.
- Generic ExplosionCreator also serves C4, Semtex, conventional missiles and other
  non-nuclear effects: remove atmospheric announce and nuclear composer from this path.
  Restore its original wave and original delayed sound (no nuclear camera-shock queue).
- Fleija/prototype/Solinium use separate cloud entities; this patch does not assign them a family.

## Implementation
- Server event serializes normalized Torex type. Existing packet retransmission carries it intact.
- Direct small-nuclear Muke packet paths now announce once with the existing NBT balefire flag:
  ExplosionNukeSmall, nuclear creeper/glyphid, DeathBlast, grenade filling, Catapult variants.
  IParticleCreator's Muke path likewise preserves that flag.
- Standard aftermath RGB .22/.008/.012; green family .10/.48/.01.
  Overlaps blend by active local aftermath weights, independently of event insertion order.
- Sun brightness blends toward .12 during the aftermath and restores smoothly as it fades.
  Sky hue does not directly set illumination. Dust still attenuates sunlight independently.
- A still-burning nearby core/mushroom can provide its existing local light until it expires;
  that separate previously requested lifetime is retained, not forcibly cut off by sky color.
- Proxy methods keep client atmosphere queries out of dedicated-server execution paths.
- Preserve existing durations, altitude gating, dust geometry, sky rendering and original impact dust.

## Validation performed without building a jar
- All 21 patches apply to pinned CE 60fea120 using a clean Git index.
- javalang parses compatible changed/new sources; unsupported modern syntax also fails in
  the base versions of NukeN2, EntityCreeperNuclear and ClientProxy.
- tools/test-explosion-afterglow.py: 20252 previous timing + 10615 color/ambient/routing checks.
- tools/test-explosion-orientation.py still passes against the final applied rendering sources.
  All these are AST/structural checks, not Java compilation, runtime networking or graphics tests.

## Required after an authorized build
1. Detonate C4/Semtex and conventional missiles: no nuclear mushroom/flash/dome/sky storm.
2. N2 retains its existing cloud but does not start the atmospheric event.
3. Ordinary nuclear bomb -> dark red aftermath; Жар-бомба -> acidic green aftermath.
4. Small green/ordinary nuclear effects use their existing balefire flag, including direct packets.
5. Day and night: full aftermath targets twilight, not daylight. Torch lighting still works.
6. Observe beyond core-light radius and near a burning core to distinguish the two inputs.
7. Overlapping red/green events, join mid-event, dimension change, above-layer observation,
   expiry/restoration, default skyboxes and shader/replacement-provider compatibility.
8. Dedicated-server startup and client join: no client-only class loading regressions.

No jar build authorized in this turn. Do not merge; main automatically builds patched HBM.
