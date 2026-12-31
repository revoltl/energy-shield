# Energy Shield

[简体中文](README.md) · English

Right-click the Energy Shield to equip it, or place it in a Curios slot. It deflects arrows and fireballs and absorbs most damage, including magic, starvation, drowning and even the void.

The shield recharges when you stop taking hits. Use vanilla enchantments to increase its capacity, speed up recovery or unlock one of six shield forms.

| Idle | Deflection | Shield break |
| :---: | :---: | :---: |
| <img src="docs/images/idle.gif" width="284" alt="A blue and gold barrier surrounds the player"> | <img src="docs/images/arrow-hit.gif" width="284" alt="The shield flashes where an arrow hits"> | <img src="docs/images/break.gif" width="284" alt="The depleted shield shatters"> |
| **Recharge** | **Swimming** | **Elytra flight** |
| <img src="docs/images/en/recharge.gif" width="284" alt="A golden pulse sweeps across the recharging shield"> | <img src="docs/images/swim.gif" width="284" alt="The shield tilts as the player swims"> | <img src="docs/images/elytra.gif" width="284" alt="The shield follows the player into a glide"> |

## General enchantments

| Enchantment | Default effect |
| --- | --- |
| Protection | Reduces the cost of absorbing damage by 5% per level. |
| Fire Protection, Blast Protection, Feather Falling | Reduces shield cost by 10% per level against the matching damage type. |
| Projectile Protection | Reduces the cost of absorbing and deflecting projectiles by 10% per level. |
| Unbreaking | Capacity = base capacity ^ (1 + 0.1 × level). With default settings, Unbreaking III raises the displayed capacity from 100 to 399. |
| Efficiency | Restores 10% more shield per level. |
| Thorns | Reflects 15% of absorbed melee damage per level back at the attacker. |
| Infinity | If **shield points exceed your health**, the shield blocks lethal damage, even `/kill`. You keep your health and lose an equal number of shield points. |
| Curse of Binding | Prevents you from removing the shield once equipped. |

Protection enchantments follow vanilla compatibility rules. If combined by commands, all applicable reductions stack. Any reduction above 100% recharges the shield.

## Shield specializations

Choose one specialization per shield. You can combine it with general enchantments.

| Impact Shield · Punch | Tide Shield · Riptide |
| :---: | :---: |
| <img src="docs/images/impact.gif" width="400" alt="Dashing into a husk"> | <img src="docs/images/tide.gif" width="400" alt="Launching into the rain with Riptide"> |
| Double-tap a movement key to dash through enemies and damage them, or to boost your elytra mid-flight. | Keep surging forward as you swim. In the rain, double-tap a movement key to launch into the air or boost your elytra. |
| **Storm Shield · Power** | **Lightning Shield · Channeling** |
| <img src="docs/images/storm.gif" width="400" alt="Bouncing off enemies in succession"> | <img src="docs/images/lightning.gif" width="400" alt="Lightning arcs through a crowd"> |
| Each level adds one midair jump. Fall more than 1.5 blocks onto an enemy to bounce and regain all jumps. | Lightning strikes your attacker. At full charge, a ring of lightning hits nearby enemies and arcs between them. |
| **Frost Shield · Frost Walker** | **Flame Shield · Fire Aspect** |
| <img src="docs/images/frost.gif" width="400" alt="A melee attacker encased in ice"> | <img src="docs/images/flame.gif" width="400" alt="A ring of fire spreads through the crowd"> |
| Freeze water underfoot. Melee attackers build up chill with each hit until they freeze solid. | Ignite melee attackers. At full heat, unleash a ring of fire that burns nearby enemies. |

Power is capped at level III on shields.

If commands add multiple specializations, only the first matching form applies. **Impact → Tide → Flame → Storm → Lightning → Frost**

---

- Minecraft 1.20.1 · Forge 47.4.30+ · Curios API 5.14.1–5.x

Install Energy Shield and Curios API on both the client and the server.

[Downloads](https://github.com/revoltl/energy-shield/releases) · [Report an issue](https://github.com/revoltl/energy-shield/issues) · Ruivo · [MIT](LICENSE)
