# Explosion patch 0018 — implementation and validation

No jar build authorized or performed. Keep the PR unmerged: merging triggers a jar build.
CI is skipped deliberately because the ordinary push/PR workflow also builds an addon jar.

## Implemented
- Independent radius/azimuth and opposite matched puff pairs remove a biased spiral in the wake.
- Stratified condensation angles, finite sphere/plane intersections, condensation bands above high-altitude origins.
- Bounded world-space dust cells, radial outward drift, fire-to-grey gradient over 100–200 blocks.
- Small airborne core burns/cools over 800 ticks (40 seconds). Legacy airborne Torex emission also stops then.
- Separate terrain-height dust copy, queried only in loaded chunks; no extra duplicate Torex trail shell.
- Ground and airborne events share atmospheric rendering; local dust duration is respectively 1200/3600 ticks.
- Orange crossfade starts in the last 200 dust ticks; retains orange for 2400 ticks after the dust stage.
- Cloud suppression follows local front arrival and altitude. Above the settling layer, normal sky returns.
- World-space dust remains visible from above even when sky cover is zero.
- Broader client illumination using CE's sun-lightmap input, distance-limited to at least 600 blocks.
  Air core and ground mushroom lifetimes control illumination independently of dust.
- Previous sky renderer is restored after the orange stage or when leaving the covered layer.

## Automated checks
- Clean-index application of all 18 patches to pinned upstream CE.
- javalang parse of new/compatible changed classes. Existing modern syntax in
  ModEventHandlerClient fails identically in base17; not a new parser regression.
- `PYTHONPATH=/tmp/vlib python tools/test-explosion-atmosphere.py`: 20252 checks of
  the actual patched Java timing AST, including local arrivals, both dust durations,
  orange expiry, above-layer view, bounds, airburst cutoff and core heat.
  Requires javalang; does NOT compile Java or execute a JVM.

## Must test after an authorized build
1. Center alignment from all viewing directions, including high mountain and air bursts.
2. Ground wake on flat/sloped terrain, world boundary, negative coordinates and unloaded chunks.
3. Air core at 0/32/40/45 seconds; fire at 100 blocks, half-cooled at 150, grey at 200+.
4. Observe the dust field from above/below; cross the layer at speed during both stages.
5. Ground dust around one minute, air dust around three minutes; then two minutes orange.
6. Distant client and mid-event join: arrival is spatial and refresh does not restart the clock.
7. Sun/moon/stars and vanilla clouds stay hidden below, restored above/afterwards.
   Vanilla cloud cancellation is observer-local, not a per-cloud-fragment radial mask.
8. Real terrain lighting and nearby lamps. Illumination is broad ambient approximation,
   not a physically shadowed point light. Shader packs and custom world providers need testing.
9. Instanced/non-instanced Torex, gamma/night vision, skyboxes disabled, multiple warheads.
10. Profile four overlapping visible events at maximum view distance. Detailed fields are
    capped at four nearest events, while the sky envelopes include all active events.

Limitations: no full Java/mod compilation or in-game checks yet. Event state is session-local.
Far atmospheric spreading deliberately accelerates as in 0017; the visible white shell remains 50 blocks/s.
