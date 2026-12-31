# Energy Shield

Right-click the Energy Shield to equip it, or place it in a Curios slot. It deflects arrows and fireballs and absorbs most damage, including magic, starvation, drowning and even the void.

The shield recharges when you stop taking hits. Use vanilla enchantments to increase its capacity, speed up recovery or unlock one of six shield forms.

| Idle | Deflection | Shield break |
| :---: | :---: | :---: |
| ![A blue and gold barrier surrounds the player](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/idle.gif) | ![The shield flashes where an arrow hits](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/arrow-hit.gif) | ![The depleted shield shatters](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/break.gif) |
| **Recharge** | **Swimming** | **Elytra flight** |
| ![A golden pulse sweeps across the recharging shield](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/en/recharge.gif) | ![The shield tilts as the player swims](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/swim.gif) | ![The shield follows the player into a glide](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/elytra.gif) |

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

On Forge 1.20.1, the Storm Shield uses **Power** instead of Wind Burst, up to level III.

| Impact Shield · Punch | Tide Shield · Riptide |
| :---: | :---: |
| ![Dashing into a husk](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/impact.gif) | ![Launching into the rain with Riptide](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/tide.gif) |
| Double-tap a movement key to dash through enemies and damage them, or to boost your elytra mid-flight. | Keep surging forward as you swim. In the rain, double-tap a movement key to launch into the air or boost your elytra. |
| **Storm Shield · Wind Burst** | **Lightning Shield · Channeling** |
| ![Bouncing off enemies in succession](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/storm.gif) | ![Lightning arcs through a crowd](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/lightning.gif) |
| Each level adds one midair jump. Fall more than 1.5 blocks onto an enemy to bounce and regain all jumps. | Lightning strikes your attacker. At full charge, a ring of lightning hits nearby enemies and arcs between them. |
| **Frost Shield · Frost Walker** | **Flame Shield · Fire Aspect** |
| ![A melee attacker encased in ice](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/frost.gif) | ![A ring of fire spreads through the crowd](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/flame.gif) |
| Freeze water underfoot. Melee attackers build up chill with each hit until they freeze solid. | Ignite melee attackers. At full heat, unleash a ring of fire that burns nearby enemies. |

If commands add multiple specializations, only the first matching form applies. **Impact → Tide → Flame → Storm → Lightning → Frost**

---

- Minecraft 1.21.1 · NeoForge 21.1+ · Curios API 9.5.1–9.x
- Minecraft 1.20.1 · Forge 47.4.30+ · Curios API 5.14.1–5.x

Install Energy Shield and Curios API on both the client and the server.

[Report an issue](https://github.com/revoltl/energy-shield/issues)
