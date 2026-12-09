# Защита от радиации — список и баланс

## A. Броня (HazmatRegistry ХБМ, множитель дозы = 1 − сопротивление)

Веса частей: шлем 0.2 · нагрудник 0.4 · поножи 0.3 · ботинки 0.1.

| Комплект | Сопротивление | Предметы |
|---|---|---|
| железо/золото | 5% | обычные доспехи |
| сталь/титан | 10% | steel_*, титановые |
| алюминиевый сплав | 15% | alloy_* |
| кобальт | 25% | cobalt_* |
| **хазмат жёлтый** | 50% | hazmat_helmet/plate/legs/boots |
| серый хазмат/ликвидатор | ~85% | hazmat_*_grey, liquidator_* |
| служба безопасности | 85% | security_* |
| **хазмат красный** | 90% | hazmat_*_red |
| CMB | 95% | cmb_* |
| **ПАА** | 97% | paa_*, hazmat_paa_* |
| старметалл | — | starmetal_* (см. HazmatRegistry) |

Дополнительно: газовые маски (gas_mask, gas_mask_m) — подсистема газов.

## B. Блоки — Σ (1/m), наша таблица (см. balance.md)

Правило «пометка защ. от радиации ⇒ в 2–3 раза сильнее» реализовано через
`IRadResistantBlock`. Классы ХБМ с этой пометкой:

- `BlockRadResistant`, `BlockRadResistantPillar` — стены/колонны.
- `BlockStorageCrateRadResistant` — сундук (дерево 0.5 → **5.0**).
- `BlockDoorGeneric` c `isRadResistant=true` — **vault_door** (2.0 → **6.0**);
  остальные двери (cargo, sliding) — обычные.
- `VaultDoor`, `BlastDoor`, `BlockSiloHatch`, `BlockSlidingBlastDoor` — шлюзы (6.0).
- `BlockNTMGlass` / `BlockNTMGlassPane` (rad-версии) — стекло (1.0 → **2.5**).
- `BlockFluidPipeSolidRadResistant`, `WireCoatedRadResistant` — трубы/провода.
- `ReinforcedLamp`, `DummyBlock*` — прочее.

Свинец (блоки/двери/трубы с "lead" в имени) — база 5.0, rad-версия 10.0.

## C. Медикаменты

- **Антирадин** (`ItemPill`): −100 к дозе за таблетку. Доза живёт в
  `HbmLivingProps`, поэтому работает нативно; при желании перепишем пропорцию.

## D. Конфиги ХБМ (сохранены)

- `GeneralConfig.enableRads` — глобальный выключатель (наш движок слушает).
- `RadiationConfig.worldRadEffects`, `hazardRate`, `enable528` — прочее.
- `RadiationConfig.chunkRadCap` → `RadiationSystemNT.RAD_MAX` (наш кламп показаний).
