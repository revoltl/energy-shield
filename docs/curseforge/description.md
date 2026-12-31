# Energy Shield

Right-click the Energy Shield to equip it, or place it in a Curios slot. It deflects arrows and fireballs and absorbs most damage, including magic, starvation, drowning and even the void. It recharges when you stop taking hits.

<img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/idle.gif" alt="Idle shield" width="32%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/arrow-hit.gif" alt="Arrow deflection" width="32%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/break.gif" alt="Shield breaking" width="32%">

<img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/en/recharge.gif" alt="Recharging" width="32%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/swim.gif" alt="Swimming" width="32%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/elytra.gif" alt="Gliding with elytra" width="32%">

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

Choose one specialization per shield. You can pair it with any general enchantment.

### Impact Shield (Punch)

Double-tap a movement key to dash and damage enemies in your path. Do the same while gliding to boost your elytra.

<img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/impact-dash.gif" alt="Dash" width="32%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/impact.gif" alt="Ramming a husk" width="32%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/impact-flight.gif" alt="Elytra boost" width="32%">

### Tide Shield (Riptide)

Surge forward as you swim. In the rain, double-tap a movement key to launch into the air or boost your elytra.

<img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/tide-swim.gif" alt="Underwater propulsion" width="32%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/tide.gif" alt="Launching into the rain" width="32%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/tide-flight.gif" alt="Elytra boost in the rain" width="32%">

### Storm Shield (Wind Burst)

Each level grants one extra midair jump. Fall more than 1.5 blocks onto an enemy to bounce and regain all your jumps. On Forge 1.20.1, use Power up to level III instead of Wind Burst.

<img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/storm-jump.gif" alt="Extra midair jumps" width="49%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/storm.gif" alt="Consecutive stomps" width="49%">

### Lightning Shield (Channeling)

Lightning strikes your attacker. At full charge, a ring of lightning erupts around you. Each chain can hit up to three enemies.

<img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/lightning-strike.gif" alt="Lightning striking an attacker" width="49%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/lightning.gif" alt="Chain lightning spreading through a crowd" width="49%">

### Frost Shield (Frost Walker)

Freeze water beneath your feet. Melee attackers are slowed and build up chill with each hit until they freeze solid.

<img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/frost-walk.gif" alt="Freezing water underfoot" width="49%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/frost.gif" alt="Freezing a melee attacker" width="49%">

### Flame Shield (Fire Aspect)

Set melee attackers on fire. At full heat, release a ring of fire that burns nearby enemies.

<img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/flame-ignite.gif" alt="Igniting a melee attacker" width="49%"> <img src="https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/flame.gif" alt="Releasing a ring of fire" width="49%">

When commands combine specializations, the shield uses the first match in this order (Impact, Tide, Flame, Storm, Lightning, Frost).

For Minecraft 1.21.1 with NeoForge or Minecraft 1.20.1 with Forge, install Energy Shield and Curios API on both the client and the server.
