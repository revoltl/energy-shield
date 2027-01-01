package com.ruivo.energyshield;

import static com.ruivo.energyshield.ShieldConfig.*;

import com.ruivo.energyshield.network.ShieldFxNet;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Server-thread state. No charge components are written to the stack or the save. */
public final class ElementalShields {
    private static final Map<ServerPlayer, Meter> METERS = new WeakHashMap<>();
    private static final Map<LivingEntity, Chill> CHILL = new WeakHashMap<>();
    private static int retaliationDepth;

    private static final class Meter {
        final ItemStack stack;
        double heat, charge;
        long lastHit;
        BlockPos lastStep;

        Meter(ItemStack stack) { this.stack = stack; }

        void setHeat(ServerPlayer p, double amount) {
            if (heat == amount) return;
            heat = amount;
            sync(p);
        }

        void setCharge(ServerPlayer p, double amount) {
            if (charge == amount) return;
            charge = amount;
            sync(p);
        }

        void sync(ServerPlayer p) {
            ShieldFxNet.send(p, ShieldFxNet.METER, new Vec3(heat / FLAME_CAPACITY.get(), 0, 0), (float)(charge / LIGHTNING_CAPACITY.get()));
        }
    }

    private static final class Chill {
        int amount;
        long decayAt, frozenUntil, nextDamage, damageUntil;
        UUID owner;
        int level;
    }

    private static Meter meter(ServerPlayer p, ItemStack stack) {
        Meter m = METERS.get(p);
        if (m == null || m.stack != stack) {
            m = new Meter(stack);
            METERS.put(p, m);
            m.sync(p);
        }
        return m;
    }

    static ShieldFxNet.Msg meterSnapshot(ServerPlayer target) {
        var m = METERS.get(target);
        if (m == null || m.stack != ShieldEvents.equipped(target)) return null;
        return new ShieldFxNet.Msg(target.getId(), ShieldFxNet.METER, (float)(m.heat / FLAME_CAPACITY.get()), 0, 0, (float)(m.charge / LIGHTNING_CAPACITY.get()));
    }

    static void clear() { METERS.clear(); CHILL.clear(); }
    static void remove(ServerPlayer p) { METERS.remove(p); }
    static boolean reacting() { return retaliationDepth > 0; }

    static void tick(ServerPlayer p, ItemStack stack) {
        int frost = ShieldSpecialization.FROST.level(stack);
        int flame = ShieldSpecialization.FLAME.level(stack);
        int lightning = ShieldSpecialization.LIGHTNING.level(stack);
        if ((frost | flame | lightning) == 0 || !p.isAlive() || p.isSpectator() || ShieldStats.charge(stack) <= 0) {
            remove(p);
            return;
        }
        var m = meter(p, stack);
        long now = p.level().getGameTime();
        if (frost > 0) walk(p, m);
        else m.lastStep = null;
        // A live rules reload can lower the capacity while a shield is already charged.
        if (flame == 0) m.setHeat(p, 0);
        else if (m.heat >= FLAME_CAPACITY.get()) m.setHeat(p, FLAME_CAPACITY.get() - 1);
        if (lightning == 0) m.setCharge(p, 0);
        else if (m.charge >= LIGHTNING_CAPACITY.get()) m.setCharge(p, LIGHTNING_CAPACITY.get() - 1);
        if (m.heat > 0 && now % FLAME_INTERVAL.get() == 0 && now - m.lastHit >= FLAME_DELAY.get()) {
            m.setHeat(p, Math.max(0, m.heat - FLAME_DECAY.get()));
        }
        if (lightning > 0 && now % LIGHTNING_INTERVAL.get() == 0 && LIGHTNING_GAIN.get() > 0
                && p.level().isThundering() && p.level().isRainingAt(p.blockPosition().above())) {
            electrify(p, m, null, LIGHTNING_GAIN.get(), lightning);
        }
        if (now % 60 == 0 && (m.heat > 0 || m.charge > 0)) m.sync(p);
    }

    private static void walk(ServerPlayer p, Meter m) {
        if (!p.onGround() || p.isPassenger() || p.isInWater() || p.getAbilities().flying) {
            m.lastStep = null;
            return;
        }
        var pos = p.blockPosition();
        if (pos.equals(m.lastStep)) return;
        m.lastStep = pos;
        int level = ShieldStats.level(m.stack, Enchantments.FROST_WALKER);
        // Boots already run their own location effects. Never mutate their active effect set.
        if (p.getItemBySlot(EquipmentSlot.FEET).getEnchantmentLevel(
                p.registryAccess().holderOrThrow(Enchantments.FROST_WALKER)) >= level) return;
        var world = p.serverLevel();
        var frost = world.registryAccess().holderOrThrow(Enchantments.FROST_WALKER).value();
        var use = new EnchantedItemInUse(m.stack, EquipmentSlot.FEET, p);
        Enchantment.applyEffects(frost.getEffects(EnchantmentEffectComponents.LOCATION_CHANGED),
                Enchantment.locationContext(world, level, p, false),
                effect -> effect.onChangedBlock(world, level, use, p, p.position(), true));
    }

    static boolean immune(ServerPlayer p, ItemStack stack, DamageSource source) {
        if (ShieldSpecialization.FROST.level(stack) <= 0 || ShieldStats.charge(stack) <= 0) return false;
        var frost = p.registryAccess().holderOrThrow(Enchantments.FROST_WALKER).value();
        return frost.isImmuneToDamage(p.serverLevel(), ShieldStats.level(stack, Enchantments.FROST_WALKER), p, source);
    }

    private static boolean valid(ServerPlayer p, LivingEntity e) {
        if (p == e || e.level() != p.level() || !e.isAlive() || !e.isAttackable() || e.isSpectator()
                || p.isAlliedTo(e) || e instanceof TamableAnimal pet && pet.isTame()) return false;
        return !(e instanceof Player other) || (!other.isCreative() && p.canHarmPlayer(other));
    }

    private static boolean nearby(ServerPlayer p, LivingEntity e, LivingEntity origin, double radius) {
        return origin != e && origin.distanceToSqr(e) <= radius*radius && valid(p, e)
                && (e instanceof Enemy || e instanceof Mob mob && mob.getTarget() == p || e instanceof Player)
                && origin.hasLineOfSight(e);
    }

    static void absorbed(ServerPlayer p, ItemStack stack, DamageSource source, double amount) {
        if (reacting() || source.is(DamageTypes.THORNS)) return;
        var attacker = source.getEntity() instanceof LivingEntity e ? e : null;
        boolean melee = attacker != null && source.getDirectEntity() == attacker && !source.is(DamageTypeTags.IS_PROJECTILE);
        react(p, stack, attacker, melee, amount, source.is(DamageTypeTags.IS_FIRE), false);
    }

    static void reflected(ServerPlayer p, ItemStack stack, Entity originalOwner) {
        if (!reacting()) react(p, stack, originalOwner instanceof LivingEntity e ? e : null, false, 0, false, true);
    }

    private static void react(ServerPlayer p, ItemStack stack, LivingEntity attacker, boolean melee,
                              double amount, boolean fire, boolean reflection) {
        int flame = ShieldSpecialization.FLAME.level(stack);
        int frost = ShieldSpecialization.FROST.level(stack);
        int lightning = ShieldSpecialization.LIGHTNING.level(stack);
        if ((flame | frost | lightning) == 0) return;
        var m = meter(p, stack);
        boolean broken = ShieldStats.charge(stack) <= 0;
        boolean direct = melee && valid(p, attacker);
        retaliationDepth++;
        try {
            if (flame > 0) {
                int level = flame;
                if (direct && FLAME_BURN.at(level) > 0) attacker.igniteForTicks(FLAME_BURN.at(level));
                if (amount > 0) m.lastHit = p.level().getGameTime();
                int capacity = FLAME_CAPACITY.get();
                double total = m.heat + amount * (fire ? FLAME_MULTIPLIER.get() : 1);
                if (total >= capacity || broken && total > 0) {
                    erupt(p, level, Math.min(1, total / capacity));
                    total = Math.clamp(total - capacity, 0, capacity - 1);
                }
                m.setHeat(p, broken ? 0 : total);
            }
            if (frost > 0) {
                int level = frost;
                boolean hitByBurst = false;
                if (broken) {
                    double radius = FROST_RADIUS.at(level);
                    ShieldFxNet.send(p, ShieldFxNet.NOVA, Vec3.ZERO, (float)-radius);
                    p.level().playSound(null,p.blockPosition(),SoundEvents.GLASS_BREAK,SoundSource.PLAYERS,1,.7f);
                    for (var e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                            e -> nearby(p,e,p,radius))) {
                        if (FROST_BURST.at(level) > 0) e.hurt(p.damageSources().thorns(p), (float)FROST_BURST.at(level));
                        chill(p,e,level);
                        hitByBurst |= e == attacker;
                    }
                }
                if (direct && !hitByBurst) chill(p,attacker,level);
            }
            if (lightning > 0) {
                electrify(p, m, attacker, reflection ? LIGHTNING_REFLECT.get() : amount, lightning);
            }
        } finally {
            retaliationDepth--;
            if (broken) remove(p);
        }
    }

    private static void erupt(ServerPlayer p, int level, double fraction) {
        double radius = FLAME_RADIUS.at(level);
        ShieldFxNet.send(p, ShieldFxNet.NOVA, Vec3.ZERO, (float)radius);
        p.level().playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1, .72f);
        var fire = new DamageSource(p.registryAccess().holderOrThrow(DamageTypes.ON_FIRE), p);
        for (var e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                e -> nearby(p,e,p,radius))) {
            if (FLAME_DAMAGE.at(level) > 0) e.hurt(fire, (float)(FLAME_DAMAGE.at(level) * fraction));
            if (FLAME_BURN.at(level) > 0) e.igniteForTicks((int)(FLAME_BURN.at(level) * fraction));
        }
    }

    private static void electrify(ServerPlayer p, Meter m, LivingEntity attacker, double gain, int level) {
        double charge = m.charge + gain;
        int capacity = LIGHTNING_CAPACITY.get();
        boolean full = charge >= capacity;
        m.setCharge(p, full ? Math.min(capacity - 1, charge - capacity) : charge);
        boolean strike = attacker != null && valid(p,attacker);
        if (!strike && !full) return;
        var shock = new DamageSource(p.registryAccess().holderOrThrow(DamageTypes.LIGHTNING_BOLT), p);
        var world = p.serverLevel();
        // Also guard discharges triggered by weather outside react().
        retaliationDepth++;
        try {
            float direct = (float)LIGHTNING_DAMAGE.at(level);
            if (strike) {
                var bolt = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(world);
                if (bolt != null) {
                    bolt.moveTo(attacker.position());
                    bolt.setVisualOnly(true);
                    world.addFreshEntity(bolt);
                }
            }
            Set<LivingEntity> seen = new HashSet<>();
            if (full) {
                double radius = LIGHTNING_RADIUS.at(level);
                ShieldFxNet.send(p, ShieldFxNet.ELECTRIC_NOVA, Vec3.ZERO, (float)radius);
                world.playSound(null,p.blockPosition(),SoundEvents.TRIDENT_THUNDER.value(),SoundSource.PLAYERS,.65f,1.45f);
                var roots = world.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(radius),
                        e -> nearby(p,e,p,radius));
                // Reserve every primary target before any chain can consume a neighbour.
                seen.addAll(roots);
                int hops = LIGHTNING_HOPS.get();
                double reach = Math.min(72, hops * radius);
                float burst = (float)LIGHTNING_BURST.at(level);
                // Share one shrinking pool instead of searching world sections for every root.
                var pool = hops == 1 || roots.isEmpty() ? List.<LivingEntity>of() :
                        world.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(reach),
                                e -> !seen.contains(e) && e.distanceToSqr(p) <= reach * reach && valid(p,e) && (e instanceof Enemy
                                        || e instanceof Mob mob && mob.getTarget()==p || e instanceof Player));
                for (var root : roots) {
                    LivingEntity from = p, target = root;
                    for (int hop=0; hop<hops; hop++) {
                        ShieldFxNet.arc(from,target);
                        // Combine direct and area damage to respect vanilla hurt immunity.
                        float damage = burst + (target == attacker ? direct : 0);
                        if (damage > 0) target.hurt(shock, damage);
                        if (hop + 1 == hops || pool.isEmpty()) break;
                        from = target;
                        target = null;
                        double best = (double)radius*radius;
                        for (var candidate : pool) {
                            double distance = from.distanceToSqr(candidate);
                            if (distance > best || !candidate.isAlive() || !from.hasLineOfSight(candidate)) continue;
                            target = candidate;
                            best = distance;
                        }
                        if (target==null) break;
                        pool.remove(target);
                        seen.add(target);
                    }
                }
            }
            if (strike && direct > 0 && !seen.contains(attacker)) attacker.hurt(shock, direct);
        } finally {
            retaliationDepth--;
        }
    }

    private static void chill(ServerPlayer p, LivingEntity e, int level) {
        if (!e.isAlive() || !e.canFreeze()) return;
        int slow = Math.min(FROST_SLOW_CAP.get(), FROST_SLOW.at(level));
        if (slow > 0 && FROST_DURATION.get() > 0) {
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FROST_DURATION.get(), slow - 1));
        }
        long now = e.level().getGameTime();
        var c = CHILL.computeIfAbsent(e,k -> new Chill());
        // Refresh the duration, never postpone the next tick by repeatedly hitting.
        if (now > c.damageUntil || c.nextDamage == 0) c.nextDamage = now + FROST_INTERVAL.get();
        c.damageUntil = Math.max(now + FROST_DAMAGE_TIME.get(), c.frozenUntil);
        c.owner = p.getUUID();
        c.level = level;
        if (!(e instanceof Mob mob) || e.getType().is(Tags.EntityTypes.BOSSES)) return;
        if (now < c.frozenUntil) return;
        c.amount = Math.min(100,c.amount + FROST_GAIN.at(level));
        c.decayAt = now + FROST_DELAY.get();
        if (c.amount >= 100) {
            c.amount = 0;
            int duration = FROST_FREEZE.at(level);
            if (duration == 0) {
                syncChill(e, c, now);
                return;
            }
            c.frozenUntil = now + duration;
            c.damageUntil = Math.max(c.damageUntil, c.frozenUntil);
            mob.getNavigation().stop();
            e.level().playSound(null,e.blockPosition(),SoundEvents.GLASS_PLACE,SoundSource.HOSTILE,1,.65f);
        }
        syncChill(e,c,now);
    }

    private static void syncChill(LivingEntity e, Chill c, long now) {
        int amount = now < c.frozenUntil ? 100 : c.amount;
        if (amount > 0) {
            // Leave the final tick to natural powder snow. Shield damage has its own clock.
            int required = e.getTicksRequiredToFreeze();
            e.setTicksFrozen(Math.max(e.getTicksFrozen(), Math.min(required-1, required*amount/100)));
        }
        ShieldFxNet.frost(e, amount, (int)Math.max(0,c.frozenUntil-now));
    }

    private static void tickFrostDamage(LivingEntity e, Chill c, long now) {
        if (now < c.nextDamage || now > c.damageUntil || FROST_DAMAGE.at(c.level) <= 0) return;
        c.nextDamage = now + FROST_INTERVAL.get();
        if (!e.canFreeze() || !(e.level().getPlayerByUUID(c.owner) instanceof ServerPlayer p)
                || !valid(p,e)) return;
        retaliationDepth++;
        try {
            e.hurt(new DamageSource(p.registryAccess().holderOrThrow(DamageTypes.FREEZE), p), (float)FROST_DAMAGE.at(c.level));
        } finally {
            retaliationDepth--;
        }
    }

    public static boolean frozen(LivingEntity e) {
        if (e.level().isClientSide()) return false;
        Chill c = CHILL.get(e);
        return c != null && e.level().getGameTime() < c.frozenUntil;
    }

    static void tickChill(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity e) || e.level().isClientSide() || CHILL.isEmpty()) return;
        var c = CHILL.get(e);
        if (c == null) return;
        long now = e.level().getGameTime();
        if (e.isAlive()) tickFrostDamage(e,c,now);
        if (!e.isAlive() || (now >= c.damageUntil && c.amount == 0 && now >= c.frozenUntil)) {
            CHILL.remove(e);
            return;
        }
        if (!(e instanceof Mob mob)) return;
        if (now < c.frozenUntil) {
            mob.setXxa(0); mob.setYya(0); mob.setZza(0);
            mob.setJumping(false);
            mob.setDeltaMovement(0,Math.min(0,mob.getDeltaMovement().y),0);
            if (now%10==0) syncChill(mob,c,now);
        } else if (c.amount > 0) {
            if (now >= c.decayAt) {
                c.amount = Math.max(0,c.amount - FROST_DECAY.get());
                if (c.amount == 0) syncChill(mob,c,now);
            }
            if (c.amount > 0 && now%10==0) syncChill(mob,c,now);
        }
    }

    static void preventAttack(LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof Mob mob && frozen(mob)) ShieldEvents.cancelIncoming(event);
    }
}
