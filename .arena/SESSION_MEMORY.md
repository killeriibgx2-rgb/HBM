# Session Memory

_Keep terse. Update every turn. Repo root /home/user/HBM._

## Current State
_AWAITING USER GAME TEST of radiation (patched HBM `NTM-CE-1.12.2-2.6.1.0.jar` run 48360404445 + addon 0.2.0 run 48360404208; replace BOTH old jars, keep mixinbooter). User chose «Позже, сначала тесты» for the ONE-JAR MERGE — so **batch 4 (queued, needs GO after tests): merge everything into a single jar** (thermal engine+HUD+blocks from addon → into patched HBM tree; drop our coremod (0 mixins) + mixinbooter dep if possible; register via their MainRegistry patch; addon NTM-Physics-Plus deprecated; our repo stays source of truth for thermal code + JUnit tests, build-hbm copies classes into CE tree). THEN pipes/steam batch (valves DEFAULT CLOSED, open ends leak, universal pipe, pumps adjustable, steam→compressor/condenser, cooling tower→condensate, EE bunker heating port) → gases/ducts → wall wires P=I²R → nuclear winter → recipes. Test checklist delivered: barrel 7.5 rad/s @1 m, dose/anti-rad, top-layer contamination levels 1–8, drop stacking/placement, decon glove, hotbar temperature-only._

## Task
Large addon for HBM's Nuclear Tech («шбм») MC 1.12.2 Forge. (1) thermophysics engine + HUD + heat-emitter — DONE (PR #1–3). (2) RADIATION — user directive: rewrite HBM CE source directly («мы просто перепишем код»), no event/mixin bridging. Engine com.hbm.radiation.field + FieldManager + RadiationSystemNT API shell; dose in native HbmLivingProps; HBM legacy radiation cut; tooltips rad/s @1 m; balance ×2.5 cap 500, anchor barrel 7.5; IRadResistantBlock ×2–3. Batch 2: surface contamination «Фукусима», activation wiring, thermal perf fix, HUD cleanup, build-hbm CI. Batch 3: pilot radiation removed from addon («дубли механик»), single-jar artifact, addon v0.2.0. Docs: docs/radiation/{balance,emitters,protection,plan}.md. Queue: one-jar merge (postponed by user until after tests) → pipes/steam → gases/ducts → wall wires → nuclear winter → recipes. Naming "NTM Physics+", modId ntmphysicsplus, pkg ru.nick.ntmphysicsplus. Jars via GH Actions; merges by assistant.

## User Constraints & Corrections
- MAIN RULE: no implementation until explicit start per phase. One-jar merge explicitly POSTPONED («Позже, сначала тесты») — do not start it before GO.
- HBM integration = direct source rewrite in upstream/ntm-ce, patches in our repo. Never propose event/mixin bridging.
- ONE radiation system only — duplicate mechanics in addon REJECTED. User wants eventually ONE jar total («зачем второй мод если можно всё в 1») — queued as batch 4.
- Batch features per build («чтобы по 10 раз не качать и не пересобирать»); build-hbm triggers on patches/ or workflow changes to main; artifact = ONE jar only (user: «дай ток необходимый джар»).
- Balance: cap 500 rad/s @1 m, all ×2.5, relative balance same; rad-resistant blocks ×2–3.
- HUD: temperature ONLY on hotbar («убери дуратские надписи… у нас дозиметр есть»); HBM geiger = dosimeter; no own dosimeter.
- Contamination spec: strongly irradiated TOP layer only («верхний слой а не в глубь»), slow accumulation, mined blocks must STACK (solved: discrete NBT levels 1..8), persists until decon.
- Docs wanted for radiation task; status answers in chat.
- «не делай что не просят, уточняй если не знаешь»; «не на глаз, не ленись лезть в код».
- Edition: NTM: CE (Warfactory-Official) is the base; EE is not. Never claim EE is CE.
- Repo: technical files only (docs/radiation/* allowed). README untouched.
- Heat engine params test-validated — never change film h=6, skin δ=0.1 etc.
- Textures: user draws in Material Maker (thread paused); seamless tiling.
- Russian, «бро», no fluff, honest engineering.

## Workspace
- /home/user/HBM — repo, branch arena/ebbc9bd4-hbm (active; main = post-PR#10).
- upstream/ntm-ce — 217 MB, EXCEEDS snapshot cap → gone each turn! Recovery: `git clone --depth 1 https://github.com/Warfactory-Official/Hbm-s-Nuclear-Tech-CE upstream/ntm-ce`, apply patches/ntm-ce/0001 + 0002 (applied cleanly on fresh HEAD before; pinned CE sha 60fea120417ee47ac36baba7e5146b9a580695b4).
- patches/ntm-ce/0001-radiation-rewrite.patch (field engine in tree, RadiationSystemNT shell, cut legacy engine+RadVisOverlay+/radvis, HazardTypeRadiation rework) + 0002-surface-contamination.patch (ContaminationField levels 1..8 int-pair NBT — 1.12.2 NO setLongArray; ContaminationHandler via HarvestDropsEvent + deprecated PlaceEvent (EntityPlaceEvent lacks getItemInHand); FieldManager getTotalRadsFromStack + emissionFromStack + contaminatePass; ExplosionChaos.decontaminate clears; addNeutronRadInfo tooltip).
- .github/workflows/build-hbm.yml — triggers push main paths patches/ntm-ce/** or itself; CE@pinned, layered patches, setup-java graalvm25, `./gradlew releaseBuild`, failure tail → ::error:: annotations (runner logs unreadable), single player jar selection (exclude -dev/-downgraded/-dev-shadow/-api/-sources/-javadoc/-java25/-slim), artifact hbm-ntm-ce-physics.
- src/main/java/ru/nick/ntmphysicsplus/ — Tags v0.2.0; thermal engine (TEST-VALIDATED constants; thermal/RadiationModel = radiative HEAT transfer — keep); ThermalWorldManager two-tier (MICRO_RADIUS=1 vs ZONE_RADIUS=6 scanner-gated); radiation packages DELETED. engine-tests green (thermal only).
- docs/radiation/*.md — balance incl. contamination table (threshold 1 rad/s, dC/dt=0.05(р−1), C0=500·2^(L−1), emission 0.25·2^(L−1) rad/s @1 m), emitters, protection, plan.
- .gitignore has upstream/; .arena/ and /tmp do not persist — rewrite memory each turn.

## Actions Taken
- Batch 2 (PR #6): ContaminationField+Handler, FieldManager contaminatePass, decon/tooltip hooks, thermal micro/full zones, HUD cleanup.
- build-hbm workflow (PR #7; `gh workflow run` 403 → push triggers), diagnostics via annotations (PR #8), setLongArray→int-pair fix (PR #9), build OK run 48354703360.
- Batch 3 (PR #10): pilot radiation stripped from addon (rm radiation pkgs + test, PhysicsPlusMain call removed, Tags 0.2.0), single-jar artifact → rebuilt: run 48360404445 selected `NTM-CE-1.12.2-2.6.1.0.jar` ✓; addon run 48360404208.
- Answered «зачем второй мод» → one-jar merge plan presented; user: postpone until after tests.

## External Sources
- Forge 1.12.2: EntityPlaceEvent lacks getItemInHand → deprecated PlaceEvent. NBTTagCompound lacks setLongArray/getLongArray → int[] pairs.
- CE jar topology: jar→reobfJar = production `NTM-CE-1.12.2-<ver>.jar`; shadeDowngradedApi/dev-shadow/downgraded/api = byproducts.
- CE activation chain: contaminate(RADIATION)→radEnv→(20t)→radBuf→HazardSystem activation (ntmNeutron)→getTotalRadsFromStack emits; decon block = decreaseRads + neutronActivateInventory(−0.005,0.9998); decon glove → ExplosionChaos.decontaminate.

## Errors & Dead Ends
- upstream/ and .arena/ do NOT persist — re-clone/re-write per turn. /tmp resets — recreate javalang venv.
- `gh workflow run` 403 — use push-path triggers only.
- Runner logs unreadable — annotations only; emit ::error:: with log tails.
- javalang fails on modern-syntax CE files — validate Java-8-syntax files only; real check = build-hbm.
- `git diff` ignores untracked — `git add -A` before diffing patches.
- Backticks in gh pr --body get executed — use --body-file.

## Key Results
- Deliverables: patched HBM `NTM-CE-1.12.2-2.6.1.0.jar` (run 48360404445, artifact hbm-ntm-ce-physics) + addon v0.2.0 (run 48360404208, artifact HBM). Replace BOTH old jars; keep mixinbooter-10.7.
- Contamination: threshold 1 rad/s; dC/dt=0.05(rate−1); L1@C=500 doubling to L8@64000; emission 0.25·2^(L−1) rad/s (L8=32); NBT `ntmContam` int level on drops (stackable); decon glove clears; top surfaces only.
- sourceStrength: 0.6283·v (v≤150), 94.25·(v/150)^0.42 above, cap 4π·500; barrel 7.5 rad/s @1 m.
- ThermalWorldManager: non-scanner 3³ micro-zone, scanner 13³ (isScanning gate).
- Engine constants (NEVER change): 0.5 m cells, bricks 4³ SoA, Douglas ADI, skin δ=0.1, G_core=k·A/(dx/2), G_air=6·A, air C=150, rad 26 dirs F=min(0.25,0.15/len), mixing 0.06/1.2√ΔT cap6/2, sleep 30@0.005; MaterialRegistry k/ρcp: AIR .026/1200, CONCRETE 1.4/2e6, BRICK .7/1.5e6, STONE 2/2.2e6, SOIL 1.5/2e6, SAND 1/1.8e6, WOOD .12/.85e6, WOOL .05/.13e6, GLASS 1/1.8e6, STEEL 50/3.6e6, COPPER 380/3.4e6, LEAD 35/.145e6, GRAPHITE 120/1.6e6, WATER .6/4.18e6, LAVA 1.5/2.5e6 ε.85, OBSIDIAN 1.5/2e6, ARMO 1.7/2.2e6, INSUL .03/.2e6; TemperatureColors ≤−40→0x2050FF, 0→0xAAAAAA, ≥+60→0xFF3C14.
- Hazmat resistances: 5/10/15/25% armor, hazYellow 50%, security 85%, hazRed 90%, cmb 95%, paa 97% (slots .2/.4/.3/.1).
- PRs #1–10 merged.
