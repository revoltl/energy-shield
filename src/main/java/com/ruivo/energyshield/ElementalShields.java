package com.ruivo.energyshield;

import com.ruivo.energyshield.network.ShieldFxNet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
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
        final ShieldSpecialization type;
        double value;
        long lastHit;
        BlockPos lastStep;
        Meter(ItemStack stack, ShieldSpecialization type) { this.stack = stack; this.type = type; }
        void set(ServerPlayer p, double amount) {
            if (value == amount) return;
            value = amount;
            sync(p);
        }
        void sync(ServerPlayer p) {
            ShieldFxNet.send(p, ShieldFxNet.METER, Vec3.ZERO,
                    (float)(value / (type == ShieldSpecialization.FLAME ? 16 : 12)));
        }
    }

    private static final class Chill {
        int amount;
        long decayAt, frozenUntil, immuneUntil;
    }

    private static Meter meter(ServerPlayer p, ItemStack stack, ShieldSpecialization type) {
        Meter m = METERS.get(p);
        if (m == null || m.type != type || m.stack != stack) {
            m = new Meter(stack, type);
            METERS.put(p, m);
            m.sync(p);
        }
        return m;
    }

    static void clear() { METERS.clear(); CHILL.clear(); }
    static void remove(ServerPlayer p) { METERS.remove(p); }
    static boolean reacting() { return retaliationDepth > 0; }

    static void tick(ServerPlayer p, ItemStack stack) {
        var type = ShieldSpecialization.resolve(stack);
        if (!p.isAlive() || p.isSpectator() || ShieldStats.charge(stack) <= 0
                || (type != ShieldSpecialization.FLAME && type != ShieldSpecialization.LIGHTNING
                    && type != ShieldSpecialization.FROST)) {
            remove(p);
            return;
        }
        var m = meter(p, stack, type);
        long now = p.level().getGameTime();
        if (type == ShieldSpecialization.FROST) {
            walk(p, m);
        } else if (now % 10 == 0) {
            if (type == ShieldSpecialization.FLAME && now - m.lastHit >= 100) m.set(p, Math.max(0, m.value - 1));
            if (type == ShieldSpecialization.LIGHTNING && p.level().isThundering()
                    && p.level().isRainingAt(p.blockPosition().above())) m.set(p, Math.min(12, m.value + 1));
            if (now % 60 == 0 && m.value > 0) m.sync(p);
        }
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
        if (ShieldSpecialization.resolve(stack) != ShieldSpecialization.FROST || ShieldStats.charge(stack) <= 0) return false;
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
        var type = ShieldSpecialization.resolve(stack);
        if (type != ShieldSpecialization.FLAME && type != ShieldSpecialization.FROST
                && type != ShieldSpecialization.LIGHTNING) return;
        var m = meter(p, stack, type);
        boolean broken = ShieldStats.charge(stack) <= 0;
        int level = ShieldStats.level(stack, type.key);
        boolean direct = melee && valid(p, attacker);
        retaliationDepth++;
        try {
            if (type == ShieldSpecialization.FLAME) {
                if (direct) attacker.igniteForSeconds(2 + 2*level);
                if (amount > 0) m.lastHit = p.level().getGameTime();
                double total = m.value + amount*(fire ? 2 : 1);
                if (total >= 16 || broken && total > 0) {
                    erupt(p, level, Math.min(1, total/16));
                    total = Math.clamp(total-16, 0, 15);
                }
                m.set(p, broken ? 0 : total);
            } else if (type == ShieldSpecialization.FROST) {
                if (direct) chill(attacker, level);
                if (broken) {
                    int radius = 3+level;
                    ShieldFxNet.send(p, ShieldFxNet.NOVA, Vec3.ZERO, -radius);
                    p.level().playSound(null,p.blockPosition(),SoundEvents.GLASS_BREAK,SoundSource.PLAYERS,1,.7f);
                    for (var e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                            e -> nearby(p,e,p,radius))) chill(e, level);
                }
            } else {
                boolean discharge = m.value >= 12 && attacker != null && valid(p, attacker) && p.hasLineOfSight(attacker);
                if (discharge) chain(p, attacker, level);
                m.set(p, broken || discharge ? 0 : Math.min(12, m.value + (reflection ? 6 : amount)));
            }
        } finally {
            retaliationDepth--;
            if (broken) remove(p);
        }
    }

    private static void erupt(ServerPlayer p, int level, double fraction) {
        int radius = 3 + level;
        ShieldFxNet.send(p, ShieldFxNet.NOVA, Vec3.ZERO, radius);
        p.level().playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1, .72f);
        var fire = new DamageSource(p.registryAccess().holderOrThrow(DamageTypes.ON_FIRE), p);
        for (var e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                e -> nearby(p,e,p,radius))) {
            e.hurt(fire, (float)((4+3*level)*fraction));
            e.igniteForSeconds((float)((2+2*level)*fraction));
        }
    }

    private static void chain(ServerPlayer p, LivingEntity first, int level) {
        var shock = new DamageSource(p.registryAccess().holderOrThrow(DamageTypes.LIGHTNING_BOLT), p);
        var world = p.serverLevel();
        world.playSound(null,p.blockPosition(),SoundEvents.TRIDENT_THUNDER.value(),SoundSource.PLAYERS,.65f,1.45f);
        Set<LivingEntity> seen = new HashSet<>();
        LivingEntity origin = p;
        LivingEntity next = first;
        int radius = 5+level;
        while (next != null && seen.size() < 2+level) {
            seen.add(next);
            ShieldFxNet.arc(origin,next);
            next.hurt(shock, 4+2*level);
            origin = next;
            final LivingEntity from = origin;
            next = world.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(radius),
                    e -> !seen.contains(e) && nearby(p,e,from,radius)).stream()
                    .min(Comparator.comparingDouble(from::distanceToSqr)).orElse(null);
        }
    }

    private static void chill(LivingEntity e, int level) {
        if (!e.canFreeze()) return;
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40,Math.min(3,level-1)));
        if (!(e instanceof Mob mob) || e.getType().is(Tags.EntityTypes.BOSSES)) return;
        long now = e.level().getGameTime();
        var c = CHILL.computeIfAbsent(e,k -> new Chill());
        if (now < c.immuneUntil) return;
        c.amount = Math.min(100,c.amount+30+10*level);
        c.decayAt = now+80;
        if (c.amount >= 100) {
            c.amount = 0;
            c.frozenUntil = now+20+10L*level;
            c.immuneUntil = c.frozenUntil+100;
            mob.getNavigation().stop();
            e.level().playSound(null,e.blockPosition(),SoundEvents.GLASS_PLACE,SoundSource.HOSTILE,1,.65f);
        }
        syncChill(e,c,now);
    }

    private static void syncChill(LivingEntity e, Chill c, long now) {
        int amount = now < c.frozenUntil ? 100 : c.amount;
        if (amount > 0) e.setTicksFrozen(Math.max(e.getTicksFrozen(), e.getTicksRequiredToFreeze()*amount/100));
        ShieldFxNet.frost(e, amount, (int)Math.max(0,c.frozenUntil-now));
    }

    public static boolean frozen(LivingEntity e) {
        if (e.level().isClientSide()) return false;
        Chill c = CHILL.get(e);
        return c != null && e.level().getGameTime() < c.frozenUntil;
    }

    static void tickChill(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide() || CHILL.isEmpty()) return;
        var c = CHILL.get(mob);
        if (c == null) return;
        long now = mob.level().getGameTime();
        if (now < c.frozenUntil) {
            mob.setXxa(0); mob.setYya(0); mob.setZza(0);
            mob.setJumping(false);
            mob.setDeltaMovement(0,Math.min(0,mob.getDeltaMovement().y),0);
            if (now%10==0) syncChill(mob,c,now);
        } else if (c.amount > 0) {
            if (now >= c.decayAt) {
                c.amount = Math.max(0,c.amount-1);
                if (c.amount == 0) syncChill(mob,c,now);
            }
            if (c.amount > 0 && now%10==0) syncChill(mob,c,now);
        } else if (now >= c.immuneUntil) CHILL.remove(mob);
    }

    static void preventAttack(LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof Mob mob && frozen(mob)) event.setCanceled(true);
    }
}
