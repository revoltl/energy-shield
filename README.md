# Energy Shield

[简体中文](README.zh-CN.md)

Right-click the Energy Shield to equip it, or place it in a Curios slot. It deflects arrows and fireballs and absorbs most damage, including magic, starvation, drowning and even the void. It recharges when you stop taking hits.

Choose to show the shield always, only when hit, or never. In on-hit mode it starts fading 10 seconds after the last hit. Active abilities still show their brief effects.

<img src="docs/images/idle.gif" alt="Idle shield" width="32%"> <img src="docs/images/arrow-hit.gif" alt="Arrow deflection" width="32%"> <img src="docs/images/break.gif" alt="Shield breaking" width="32%">

<img src="docs/images/en/recharge.gif" alt="Recharging" width="32%"> <img src="docs/images/swim.gif" alt="Swimming" width="32%"> <img src="docs/images/elytra.gif" alt="Gliding with elytra" width="32%">

## General enchantments

- **Protection** reduces shield cost by 5% per level.
- **Fire Protection**, **Blast Protection** and **Feather Falling** reduce shield cost by 10% per level for the matching damage type.
- **Projectile Protection** reduces the cost of absorbing or deflecting projectiles by 10% per level.
- **Unbreaking** raises shield capacity to `base capacity ^ (1 + 0.1 × level)`.
- **Efficiency** increases the amount restored by 10% per level.
- **Thorns** reflects 15% of absorbed melee damage per level.
- **Infinity** blocks lethal damage, even `/kill`, when shield points exceed your current health. You keep your health and spend that many shield points.
- **Curse of Binding** prevents you from removing the shield.

Protection enchantments follow vanilla compatibility rules. If commands combine them, all applicable reductions stack. Any reduction above 100% recharges the shield.

## Shield specializations

Combine a plain Energy Shield with any shield on an anvil to merge enchantments. Shield fusion is off by default. Enable it to combine up to six specializations. Lightning on the left and Tide on the right make a Lightning Tide Shield.

### Impact Shield (Punch)

Double-tap a movement key to dash and damage enemies in your path. Do the same while gliding to boost your elytra.

<img src="docs/images/impact-dash.gif" alt="Dash" width="32%"> <img src="docs/images/impact.gif" alt="Ramming a husk" width="32%"> <img src="docs/images/impact-flight.gif" alt="Elytra boost" width="32%">

### Tide Shield (Riptide)

Surge forward as you swim. In the rain, double-tap a movement key to launch into the air or boost your elytra.

<img src="docs/images/tide-swim.gif" alt="Underwater propulsion" width="32%"> <img src="docs/images/tide.gif" alt="Launching into the rain" width="32%"> <img src="docs/images/tide-flight.gif" alt="Elytra boost in the rain" width="32%">

### Storm Shield (Power)

Each level grants one extra midair jump. With an Elytra equipped, start gliding first, then press Jump to spend a jump boosting in the direction you look. Land on an enemy after falling more than 1.5 blocks or hit one while gliding to bounce and regain all jumps. Power goes up to level V on shields.

<img src="docs/images/storm-jump.gif" alt="Extra midair jumps" width="32%"> <img src="docs/images/storm.gif" alt="Consecutive stomps" width="32%"> <img src="docs/images/storm-flight.gif" alt="Elytra boost and midair collision" width="32%">

### Lightning Shield (Channeling)

Lightning strikes your attacker. At full charge, a ring of lightning erupts around you. Each chain can hit up to three enemies.

<img src="docs/images/lightning-strike.gif" alt="Lightning striking an attacker" width="49%"> <img src="docs/images/lightning.gif" alt="Chain lightning spreading through a crowd" width="49%">

### Frost Shield (Frost Walker)

Freeze water beneath your feet. Melee attackers slow down, take frost damage over time and freeze solid as chill builds up. When the shield breaks, it damages nearby enemies and chills them.

<img src="docs/images/frost-walk.gif" alt="Freezing water underfoot" width="32%"> <img src="docs/images/frost.gif" alt="Freezing a melee attacker" width="32%"> <img src="docs/images/frost-break.gif" alt="Frost burst when the shield breaks" width="32%">

### Flame Shield (Fire Aspect)

Set melee attackers on fire. At full heat, release a ring of fire that burns nearby enemies.

<img src="docs/images/flame-ignite.gif" alt="Igniting a melee attacker" width="49%"> <img src="docs/images/flame.gif" alt="Releasing a ring of fire" width="49%">

With both Impact and Tide, double-tapping a movement key triggers Riptide in open rain and a dash otherwise. You can give the dash priority in the settings.

For Minecraft 1.20.1 (Forge), install Energy Shield and Curios API on both the client and the server.
