> **Forge 1.20.1 development branch** · [Port status and plan (Chinese)](docs/forge-1.20.1.md). Damage absorption is not implemented yet. The original 1.21.1 feature overview follows.

# Energy Shield

[简体中文](README.md) | English

<p align="center"><img src="docs/images/cover.png" width="220" alt="Energy Shield cover art"></p>

Energy Shield is a protective curio that can be worn in a Curios slot. Once equipped, it projects a spherical barrier around the wearer that absorbs most incoming damage, deflects arrows, fireballs and shulker bullets, and recharges on its own after the wearer leaves combat. Its capacity, recovery behaviour, projectile costs and enchantment scaling are all configurable, and the item itself can be enchanted like regular equipment.

The mod targets Minecraft 1.21.1 and NeoForge, and ships with complete English and Simplified Chinese text, instance-wide global rules separate from local display settings, and a three-dimensional shield effect that works alongside shaders.

## In-Game Footage

<p align="center"><img src="docs/images/stage-orbit.gif" width="760" alt="Orbit shot on the stage"></p>

| Idle shield | Projectile impact |
| --- | --- |
| <img src="docs/images/idle.gif" width="400" alt="Idle shield"> | <img src="docs/images/arrow-hit.gif" width="400" alt="Projectile impact"> |
| **Elytra flight** | **Swimming pose** |
| <img src="docs/images/elytra.gif" width="400" alt="Elytra flight"> | <img src="docs/images/swim.gif" width="400" alt="Swimming pose"> |

<p align="center"><img src="docs/images/break.gif" width="600" alt="Shield shatter"></p>

| Shield HUD | Recovery pulses |
| --- | --- |
| <img src="docs/images/en/hud-hit.gif" width="400" alt="Shield HUD"> | <img src="docs/images/en/recharge.gif" width="400" alt="Recovery pulses"> |
| **Protection healing** | **Thunderstorm night** |
| <img src="docs/images/heal.gif" width="400" alt="Protection healing"> | <img src="docs/images/natural-rain.gif" width="400" alt="Thunderstorm night"> |

## Equipping and Appearance

- The mod adds a dedicated Curios slot for players (slot identifier `curio`). Placing Energy Shield in that slot activates it; the item can also be equipped directly by right-clicking while held.
- The item name is rendered in gold-orange, matching the end of the shield HUD gradient. Its tooltip lists the current shield value and effective capacity, the damage types it guards against, the out-of-combat recovery behaviour and the enchantment notice.
- The item icon is composed of four independent 16×16 animated layers: a static border, a pulsing core, a light sweep and fragments. Their frame counts and frame timings are offset from one another.
- The shield around the character is a Goldberg polyhedron with a default radius of 1.5 blocks and its centre placed at 54% of the wearer's height. The shield and its ground ring follow the wearer's body axes, so they stay aligned while standing, sneaking, riding, gliding with elytra, spinning with Riptide, swimming and crawling.
- In first person, the lattice and soft glow remain visible around the edges of the screen; the lattice opacity can be lowered in the client settings.
- The shield has distinct idle, recovery, impact, healing, shatter and fade states, each with its own shockwaves, sparks, dust, fragments and ground glow. Its sounds are layered from vanilla sound events and cover activation, reaching full charge, recovery pulses, impacts, healing, thorns, shattering and fading.

## Protection Mechanics

### Damage Absorption

The shield absorbs the configured share of incoming damage, 100% by default; any remaining damage is dealt to the wearer as usual. Each absorbed hit grants brief invulnerability frames, 10 ticks by default or 0 to disable them, which helps against rapid multi-hit damage such as slimes.

Shield consumption is calculated as follows:

```text
absorbed damage = incoming damage × absorption ratio
reduction        = Protection level × 5% + matching specialised protection levels × 10%
shield cost      = absorbed damage × (1 − reduction)
```

The reduction can exceed 100%, in which case the shield cost becomes negative and the difference heals the shield instead. Such a hit displays the healing effect and plays its corresponding sound. Melee, projectiles, explosions, fire, magic, falling and other common damage types are covered. Damage from `out_of_world` can also be absorbed, while `generic_kill` requires Infinity to block.

### Projectile Deflection

When deflection is enabled, incoming arrows, fireballs and shulker bullets are turned aside and play a directional impact effect. Each deflection consumes shield energy, either as a flat cost (5 points by default) or as a percentage of effective capacity (5% by default). Projectile Protection reduces deflection cost by 10% per level, and a negative result heals the shield. A deflection is not performed if the shield cannot pay the cost.

### Thorns

After the shield absorbs a melee hit, Thorns deals `absorbed damage × Thorns level × 15%` back to the attacker. No extra shield energy is consumed by default; enabling "Thorns costs shield energy" makes each reflection consume additional shield equal to the reflected damage. Thorns does not trigger on projectile damage or Thorns damage.

## Recovery

- **When recovery begins:** After the wearer stops taking hits or using the shield, a delay must pass before recovery starts. The default delay is 5 seconds after a hit or shield use, and 10 seconds after the shield breaks, with the break delay taking precedence. Taking another hit during the delay restarts the timer.
- **Recovery modes:** Recovery can restore a percentage of effective capacity or a flat amount per second. The percent mode restores 1% of effective capacity per second by default, and the flat mode restores 1 point per second by default. Both settle in intervals of 0.5 seconds.
- **Accelerating recovery:** Enabled by default. Recovery starts at the starting speed ratio and ramps up linearly over time until it reaches the cap. Defaults are a 0% starting ratio, +5% per second and a 400% cap; the ramp resets after a hit or a break.
- **Efficiency:** In both recovery modes, base recovery is multiplied by `1 + Efficiency level × 10%`.

### Specialized shields

![七种护盾 / Seven shield forms](docs/specializations/variants.png)

| Impact | Tide | Storm |
| --- | --- | --- |
| ![Impact](docs/specializations/impact.png) | ![Tide](docs/specializations/tide.png) | ![Storm](docs/specializations/storm.png) |
| **Flame** | **Lightning** | **Frost** |
| ![Flame](docs/specializations/flame.png) | ![Lightning](docs/specializations/lightning.png) | ![Frost](docs/specializations/frost.png) |

Equip a charged shield in Curios. Moves cost no additional energy. Breaking or removing the shield stops propulsion. While gliding, double-tap to boost with Punch or, in exposed rain, Riptide. The impulse preserves momentum and leaves steering to the elytra. Movement uses your bound keys and supports diagonals.

| Enchantment | Controls | Scaling at level L |
| --- | --- | --- |
| Punch | Double-tap a direction within seven ticks, even in midair. The first hit refunds half the one-second cooldown. | Aim for 2 + 2L blocks and deal 1 + 3L damage. |
| Riptide | Swim to propel yourself along your view direction. Double-tap in exposed rain to launch every 0.6 seconds. | About 6 + 6L blocks/s in water and 4 + 4L blocks per rain launch at normal levels. |
| Wind Burst | Release and press jump in midair for one extra jump per level. Land to refill. Fall over 1.5 blocks onto a foe. Sneak to skip the bounce. | Radius of 2 + L blocks, with increasing damage and bounce height. |

The Energy Shield creative tab and JEI list a plain shield and six variants at vanilla maximum levels. They share one item ID. Their names, icons and fields follow their enchantments. A grindstone restores the plain appearance once the specialization is removed. Custom names take precedence.

Specializations are mutually exclusive on shields. For command-made combinations, the first matching entry wins in this order — Punch, Riptide, Fire Aspect, Wind Burst, Channeling, Frost Walker. Other enchantments stay on the stack. Ordinary protection rules are unchanged.

Air jumps and stomps reset the current fall distance. A successful stomp refills all air jumps. Air jumps and stomps are disabled while gliding. The next landing can still hurt. Momentum, collisions and latency affect travel distance.

Vanilla acquisition and level limits apply. Higher command levels still scale, with diminishing speed gains near the vanilla velocity packet limit. Elemental counters use damage absorbed before protection discounts. Infinity saves do not build charge or heat.

### Elemental counters

- **Fire Aspect** ignites melee attackers for 2 + 2L seconds. Absorbed hits build heat, doubled for fire. At 16 heat a ring deals 4 + 3L fire damage within 3 + L blocks and ignites enemies. A break releases a proportional burst, at most once per hit. Heat decays by 2 per second after 5 seconds without hits.
- **Frost Walker** applies vanilla frosted ice and hot-floor immunity while charged. Boot and shield radii do not stack. Melee attackers are slowed for 2 seconds and gain 30 + 10L percentage points of chill. Full chill encases mobs for 3 + 1.5L seconds. Chill can build again immediately after thawing. Chill decays by 20 points per second after 4 seconds. A break applies chill within 3 + L blocks. Players and bosses are only slowed. Freeze-immune entities are exempt.
- **Channeling** immediately strikes the attacker or original shooter for 3 + 2L damage. Gain 1 charge per damage absorbed, 6 per reflection or 2 per second in an exposed thunderstorm. At 12 charge, every visible enemy within 4 + L blocks starts a chain to up to two more visible enemies, nearest first, with the same range per hop. Each target takes 4 + 2L damage once per pulse, stacking with the direct strike. Unequipping or breaking the shield clears charge.

### Infinity

Infinity works with any specialization. If charge strictly exceeds current health, a lethal hit after absorption, a `/kill` command or a forced death routed through the NeoForge death event can trigger a save. The shield pays the current health amount once and preserves health. Equal charge is insufficient. At 16 health, two saves reduce 40 charge to 24 and then 8.

The activation shows the equipped shield with totem sound and particles. It consumes no totem and grants no status effects. The command may still report a kill. All shield forms keep their animated icons without the default enchantment glint.

## Enchantments

Energy Shield can receive the following vanilla enchantments at an enchanting table or an anvil. Vanilla enchantments outside this list, including Mending, cannot be applied to the item. The vanilla exclusivity rules for protection enchantments are kept: Protection is mutually exclusive with Fire Protection, Blast Protection and Projectile Protection, while Feather Falling may coexist with the other protection enchantments.

| Enchantment | Effect | Calculation | Default coefficient per level |
| --- | --- | --- | --- |
| Unbreaking | Raises effective shield capacity up to 2⁵² points | `effective capacity = capacity ^ (1 + level × coefficient)` | 0.10 |
| Protection | Reduces shield cost for all damage | +5% reduction per level | 0.05 |
| Fire Protection | Reduces shield cost for fire damage | +10% reduction per level, matching fire damage only | 0.10 |
| Blast Protection | Reduces shield cost for explosion damage | +10% reduction per level, matching explosion damage only | 0.10 |
| Projectile Protection | Reduces shield cost for projectile damage and deflection cost | +10% reduction per level | 0.10 |
| Feather Falling | Reduces shield cost for fall damage | +10% reduction per level, matching fall damage only | 0.10 |
| Efficiency | Increases shield recovery | `recovery = base recovery × (1 + level × coefficient)` | 0.10 |
| Infinity | Prevents lethal damage | Pay current health in charge when charge exceeds health | I |
| Thorns | Reflects part of absorbed melee damage | `reflected = absorbed damage × level × coefficient` | 0.15 |
| Curse of Binding | Prevents removing the item once equipped | Vanilla behaviour | — |

## Crafting Recipe

Craft Energy Shield in a crafting table using the following 3×3 shaped recipe, yielding one item:

| Turtle Scute | Shulker Shell | Turtle Scute |
| --- | --- | --- |
| Nautilus Shell | Shield | Nautilus Shell |
| Armadillo Scute | Shulker Shell | Armadillo Scute |

## Configuration

Configuration is available through NeoForge's mod configuration screens, accessible from the title screen or the in-game pause menu. Settings are split into global rules and display options.

### Global Rules

The file is `config/energy_shield-common.toml`. It is an instance-level configuration shared by every world and save in the instance. In singleplayer and on a LAN host it can be edited from the title screen or in game; on a dedicated server the server's file is authoritative, and clients receive the current values on login and when the rules change so that tooltips show the correct capacity.

| Group | Option | Default |
| --- | --- | --- |
| Basics | Shield capacity (points) | 100 |
| Basics | Damage absorption (%) | 100 |
| Basics | Invulnerability frames (ticks) | 10 |
| Recovery | Recovery mode | Percent of capacity |
| Recovery | Percent per second (%) | 1.0 |
| Recovery | Points per second | 1.0 |
| Recovery | Accelerating recovery | Enabled |
| Recovery | Starting speed ratio (%) | 0.0 |
| Recovery | Speed ramp per second (%) | 5.0 |
| Recovery | Speed ratio cap (%) | 400.0 |
| Recovery | Delay after hit (s) | 5.0 |
| Recovery | Delay after break (s) | 10.0 |
| Projectiles | Deflect projectiles | Enabled |
| Projectiles | Deflection cost mode | Flat points |
| Projectiles | Flat deflection cost | 5.0 |
| Projectiles | Percent deflection cost (%) | 5.0 |
| Enchantment scaling | Unbreaking exponent per level | 0.10 |
| Enchantment scaling | Protection reduction per level | 0.05 |
| Enchantment scaling | Specialised protection reduction per level | 0.10 |
| Enchantment scaling | Efficiency recovery bonus per level | 0.10 |
| Enchantment scaling | Thorns reflection per level | 0.15 |
| Enchantment scaling | Thorns costs shield energy | Disabled |

### Display Options

The file is `config/energy_shield-client.toml`. These options apply only to the local client and do not affect server-side calculations.

| Option | Default | Description |
| --- | --- | --- |
| Shield scale | 1.5 | Radius multiplier of the shield sphere; 1.0 equals one block |
| Hide shield in first person | Off | Hides only your shield and world effects. Keeps HUD, activation and audio. |
| First-person lattice opacity (%) | 100 | Visibility of the lattice in first person |
| Show shield effects | Enabled | Damage and values are still processed when disabled |
| Show shield value | Enabled | Whether to show the shield value above the hotbar |
| Shield sound volume (%) | 100 | Volume of shield sound effects; 0 mutes them |

## Compatibility and Notes

- **Requirements:** Minecraft 1.21.1, NeoForge 21.1 or newer, and Curios 9.5.1 through 9.x. Both client and server must install the mod.
- **Multiplayer:** Damage absorption, recovery, deflection and enchantment settlement are handled on the server. Global rules follow the server configuration, while display options are chosen locally by each client.
- **Shaders:** Shield effects are drawn in world space and work alongside common shader packs, but no shader mod is required.
- **Enchantment limits:** Mending is not supported, and protection enchantments retain their vanilla exclusivity rules.
- **Damage exceptions:** `generic_kill` damage such as `/kill` bypasses shields without an eligible Infinity save, while `out_of_world` damage can be absorbed.

## Building

JDK 21 is required. Run the following from the project root:

```bash
./gradlew build
```

On Windows, use `gradlew.bat build`. The built jar is written to `build/libs/energy_shield-2.6.2.jar`.

## License and Author

- Author: Ruivo
- License: MIT, see [LICENSE](LICENSE)
