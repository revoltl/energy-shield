# Energy Shield

<p style="text-align: center;"><img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/stage-orbit.gif" width="680" alt="Energy Shield orbit view on a stage at night"></p>

Energy Shield is a wearable curio for Minecraft 1.21.1 (NeoForge). Once equipped, it projects a spherical barrier around the wearer that absorbs most incoming damage, deflects arrows, fireballs and shulker bullets, and recharges automatically after combat. The item supports a full enchantment set, and its capacity, recovery, deflection costs and enchantment scaling can be configured through instance-wide global rules and local display settings.

## Showcase

<p style="text-align: center;"><img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/idle.gif" width="620" alt="Idle spherical shield around the wearer"></p>

<p style="text-align: center;"><img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/arrow-hit.gif" width="620" alt="Deflecting an arrow with a directional impact burst"></p>

<p style="text-align: center;"><img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/break.gif" width="620" alt="Shield shattering with golden fragments and a shockwave"></p>

<p style="text-align: center;"><img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/elytra.gif" width="620" alt="Shield aligned with elytra flight"></p>

<p style="text-align: center;"><img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/en/recharge.gif" width="620" alt="Shield recharging with animated HUD deltas"></p>

<p style="text-align: center;"><img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/natural-rain.gif" width="620" alt="Energy Shield in a thunderstorm at night"></p>

## Features

- **Spherical shield**: a 3D barrier with a ground glow that follows the wearer's body axes during standing, sneaking, riding, elytra flight, swimming and crawling.
- **Damage absorption**: absorbs the configured share of most damage types and grants brief invulnerability frames after each absorbed hit.
- **Projectile deflection**: arrows, fireballs and shulker bullets are turned aside, with a configurable flat or percentage energy cost.
- **Out-of-combat recharge**: recovery starts after a configurable delay, in percent or flat mode, with an optional acceleration ramp.
- **Shield states and effects**: idle, recovery pulses, directional impacts, healing, shatter with fragments and shockwaves, and fade-out.
- **Animated HUD**: shows current shield and capacity above the hotbar with blue-to-orange gradient text and red or green deltas.
- **Four-layer animated item icon** and layered vanilla-style sound effects.
- **Global rules and local display settings**, editable from NeoForge's configuration screens.
- **Void damage handling**: `out_of_world` damage can be absorbed while `generic_kill` (`/kill`) bypasses the shield.

## Enchantments

Energy Shield accepts the following vanilla enchantments at an enchanting table or an anvil. Mending is not supported. Protection enchantments keep their vanilla exclusivity rules: Protection is mutually exclusive with Fire Protection, Blast Protection and Projectile Protection, while Feather Falling may coexist with them.

| Enchantment | Effect | Calculation | Default per level |
| --- | --- | --- | --- |
| Unbreaking | Raises effective shield capacity | `effective capacity = capacity ^ (1 + level × coefficient)` | 0.10 |
| Protection | Reduces shield cost for all damage | +5% reduction per level | 0.05 |
| Fire Protection | Reduces shield cost for fire damage | +10% reduction per level | 0.10 |
| Blast Protection | Reduces shield cost for explosion damage | +10% reduction per level | 0.10 |
| Projectile Protection | Reduces projectile damage and deflection cost | +10% reduction per level | 0.10 |
| Feather Falling | Reduces shield cost for fall damage | +10% reduction per level | 0.10 |
| Efficiency | Increases shield recovery | `recovery = base recovery × (1 + level × coefficient)` | 0.10 |
| Thorns | Reflects part of absorbed melee damage | `reflected = absorbed damage × level × coefficient` | 0.15 |
| Curse of Binding | Prevents removing the item once equipped | Vanilla behaviour | — |

When the combined protection reduction exceeds 100%, shield cost becomes negative and the difference heals the shield instead.

## Crafting

Craft Energy Shield in a crafting table with the following 3×3 shaped recipe, yielding one item:

| Turtle Scute | Shulker Shell | Turtle Scute |
| --- | --- | --- |
| Nautilus Shell | Shield | Nautilus Shell |
| Armadillo Scute | Shulker Shell | Armadillo Scute |

## Configuration

Global rules are stored in `config/energy_shield-common.toml` and shared by every world in the instance. On a dedicated server the server's file is authoritative, and clients receive the current values for tooltips. Defaults include 100 capacity, 100% absorption, 10 invulnerability ticks, 1% recovery per second, +5% acceleration per second up to 400%, 5-second recovery delay after a hit, 10-second delay after breaking, and a flat 5-point deflection cost.

Client display options are stored in `config/energy_shield-client.toml` and only affect the local player: shield scale, first-person lattice opacity, effect visibility, HUD visibility and shield sound volume.

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1 or newer
- Curios API 9.5.1 to 9.x (required dependency)
- Install on both client and server

## Links

- Source and documentation: https://github.com/revoltl/energy-shield
- Issue tracker: https://github.com/revoltl/energy-shield/issues

## License

MIT
