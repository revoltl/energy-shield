# Energy Shield

Right-click the Energy Shield to equip it, or place it in a Curios slot. It deflects arrows and fireballs and absorbs most damage, including magic, starvation, drowning and even the void. It recharges when you stop taking hits.

Choose to show the shield always, only when hit, or never. In on-hit mode it starts fading 10 seconds after the last hit. Active abilities still show their brief effects.

![Idle shield, arrow deflection and shield break](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/curseforge/images/shield.gif)

![Recharging, swimming and gliding](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/curseforge/images/recharge.gif)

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

![Dashing, ramming an enemy and boosting elytra flight](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/curseforge/images/impact.gif)

### Tide Shield (Riptide)

Surge forward as you swim. In the rain, double-tap a movement key to launch into the air or boost your elytra.

![Swimming with Riptide, launching in the rain and boosting elytra flight](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/curseforge/images/tide.gif)

### Storm Shield (Wind Burst)

Each level grants one extra midair jump. While gliding with an Elytra, press Jump to spend a jump and boost forward. Hit an enemy while gliding or land on one after falling more than 1.5 blocks to bounce and regain all your jumps. On Forge 1.20.1, use Power up to level V instead of Wind Burst.

![Midair jumps, stomping and boosting into an enemy while gliding](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/curseforge/images/storm.gif)

### Lightning Shield (Channeling)

Lightning strikes your attacker. At full charge, a ring of lightning erupts around you. Each chain can hit up to three enemies.

![Direct lightning strikes and chain lightning](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/curseforge/images/lightning.gif)

### Frost Shield (Frost Walker)

Freeze water beneath your feet. Melee attackers slow down, take frost damage over time and freeze solid as chill builds up. When the shield breaks, it damages and chills nearby enemies.

![Walking on water, freezing an attacker and releasing a frost burst](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/curseforge/images/frost.gif)

### Flame Shield (Fire Aspect)

Set melee attackers on fire. At full heat, release a ring of fire that burns nearby enemies.

![Igniting attackers and releasing a ring of fire](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/curseforge/images/flame.gif)

With both Impact and Tide, double-tapping a movement key triggers Riptide in open rain and a dash otherwise. You can give the dash priority in the settings.

For Minecraft 1.21.1 with NeoForge or Minecraft 1.20.1 with Forge, install Energy Shield and Curios API on both the client and the server.
