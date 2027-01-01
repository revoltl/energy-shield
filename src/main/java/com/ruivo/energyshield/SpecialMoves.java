package com.ruivo.energyshield;

import static com.ruivo.energyshield.ShieldConfig.*;

import com.ruivo.energyshield.network.ShieldFxNet;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;

/** Only the server decides which move is legal and which targets were crossed. */
public final class SpecialMoves {
    private static final Map<UUID, SpecialMoves> ACTIVE = new HashMap<>();
    private final Map<Integer, Long> hits = new HashMap<>();
    private Vec3 last, direction;
    private double remaining, speed;
    private float fall;
    private long ready, nextBounce, nextBoost, lastTick, expires;
    private int lastGlideTarget = -1;
    private byte mode;
    private boolean refunded, swimming, glideBoost;
    private int jumpsLeft;
    private Vec3 movement = Vec3.ZERO;
    private net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world;

    static void clear() { ACTIVE.clear(); }
    static void remove(UUID id) { ACTIVE.remove(id); }

    static void stop(ServerPlayer p) {
        var m = ACTIVE.get(p.getUUID());
        if (m != null) {
            m.finish(p);
            m.last = null;
            m.fall = 0;
            m.jumpsLeft = 0;
            m.lastGlideTarget = -1;
            m.movement = Vec3.ZERO;
            m.hits.clear();
        }
    }

    private static boolean usable(ServerPlayer p, ItemStack s) {
        return !s.isEmpty() && p.isAlive() && !p.isSpectator() && !p.isPassenger()
                && !p.isSleeping() && !p.getAbilities().flying
                && ShieldStats.charge(s) > 0;
    }

    static void knockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            var m = ACTIVE.get(p.getUUID());
            if (m != null && m.mode == ShieldFxNet.DASH) event.setCanceled(true);
        }
    }

    public static void request(ServerPlayer p, int keys) {
        if (keys == ShieldFxNet.AIR_JUMP) {
            airJump(p);
            return;
        }
        int forward = (keys & 1) - ((keys >> 1) & 1);
        int left = ((keys >> 2) & 1) - ((keys >> 3) & 1);
        if (keys > 15 || (forward == 0 && left == 0)) return;
        long now = p.level().getGameTime();
        var m = ACTIVE.get(p.getUUID());
        if (m == null || now < m.ready || m.mode != 0) return;
        var stack = ShieldEvents.equipped(p);
        if (!usable(p, stack)) return;
        int tide = ShieldSpecialization.TIDE.level(stack);
        int impact = ShieldSpecialization.IMPACT.level(stack);
        if (tide > 0 && p.isInWater() && p.isSwimming()) return;
        boolean rain = tide > 0 && (impact == 0 || ShieldConfig.PREFER_TIDE.get())
                && p.level().isRainingAt(p.blockPosition().above());
        int level = rain ? tide : impact;
        if (level == 0) return;
        Vec3 ahead = Vec3.directionFromRotation(rain || p.isFallFlying() ? p.getXRot() : 0, p.getYRot());
        Vec3 side = Vec3.directionFromRotation(0, p.getYRot() - 90);
        m.direction = ahead.scale(forward).add(side.scale(left)).normalize();
        m.remaining = (rain ? TIDE_DISTANCE : IMPACT_DISTANCE).at(level);
        if (m.remaining <= 0) return;
        double glideFactor = (rain ? TIDE_GLIDE_FACTOR : IMPACT_GLIDE_FACTOR).get();
        if (p.isFallFlying() && glideFactor == 0) return;
        m.speed = Math.min(3.8, m.remaining / (rain ? 7 : 5));
        m.expires = now + 4 + (long)Math.ceil(m.remaining / m.speed);
        boolean gliding = p.isFallFlying();
        if (rain) {
            m.ready = now + (gliding ? ShieldConfig.TIDE_GLIDE_COOLDOWN_TICKS : ShieldConfig.TIDE_SURGE_COOLDOWN_TICKS).get();
        } else {
            m.ready = now + (gliding ? ShieldConfig.IMPACT_GLIDE_COOLDOWN_TICKS : ShieldConfig.IMPACT_DASH_COOLDOWN_TICKS).get();
        }
        m.refunded = false;
        m.swimming = false;
        m.last = p.position();
        m.begin(p, rain ? ShieldFxNet.SURGE : ShieldFxNet.DASH);
        if (gliding) {
            // One impulse, then leave steering, drag and collision response to Elytra physics.
            m.glideBoost = true;
            m.glideImpulse(p, m.direction, scaledSpeed(m.speed * glideFactor));
        } else m.push(p);
    }

    private void glideImpulse(ServerPlayer p, Vec3 axis, double impulse) {
        Vec3 carry = movement.lengthSqr() > .001 ? movement : p.getDeltaMovement();
        Vec3 boost = carry.add(axis.scale(impulse));
        if (boost.lengthSqr() > 3.8*3.8) boost = boost.normalize().scale(3.8);
        p.setDeltaMovement(boost);
        p.hurtMarked = true;
    }

    // A jump press is observed before vanilla opens the wings. Reserve that press
    // even while ascending, when the player isn't allowed to start gliding yet.
    public static boolean hasWings(Player p) {
        var chest = p.getItemBySlot(EquipmentSlot.CHEST);
        return chest.getItem() instanceof ElytraItem || chest.canElytraFly(p);
    }

    private static void airJump(ServerPlayer p) {
        var m = ACTIVE.get(p.getUUID());
        if (m == null || m.jumpsLeft <= 0 || m.world != p.level().dimension() || p.onGround()
                || p.isInWater() || p.isInLava() || p.onClimbable() || p.isSwimming()) return;
        var stack = ShieldEvents.equipped(p);
        if (!usable(p, stack)) return;
        int level = ShieldStats.level(stack, ShieldSpecialization.STORM.key);
        boolean glide = p.isFallFlying();
        long now = p.level().getGameTime();
        if (level <= 0 || (glide ? now < m.nextBoost : hasWings(p))) return;
        int available = Math.min(m.jumpsLeft, STORM_JUMPS.at(level));
        if (available == 0) return;
        double impulse = (glide ? STORM_BOOST : STORM_LIFT).at(level);
        if (impulse <= 0) return;
        m.jumpsLeft = available - 1;
        if (glide) {
            m.nextBoost = now + ShieldConfig.STORM_GLIDE_COOLDOWN_TICKS.get();
            Vec3 axis = p.getLookAngle();
            m.glideImpulse(p, axis, scaledSpeed(impulse));
            ShieldFxNet.send(p, ShieldFxNet.STORM_BOOST, axis, 1.5f);
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .7f, 1.3f);
            return;
        }
        m.fall = 0;
        m.last = p.position();
        p.resetFallDistance();
        var v = p.getDeltaMovement();
        double y = Math.max(v.y, scaledSpeed(impulse));
        p.setDeltaMovement(v.x, y, v.z);
        // Player motion is simulated locally. A full velocity packet would erase sprint momentum.
        ShieldFxNet.jumpVelocity(p, y);
        ShieldFxNet.send(p, ShieldFxNet.STOMP, Vec3.ZERO, 1.5f);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .7f, 1.3f);
    }

    private void begin(ServerPlayer p, byte kind) {
        mode = kind;
        hits.clear();
        ShieldFxNet.send(p, kind, direction, swimming ? 6 : (float)(remaining / speed + 2));
        p.level().playSound(null, p.blockPosition(), kind == ShieldFxNet.DASH ?
                SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.TRIDENT_RIPTIDE_2,
                SoundSource.PLAYERS, .8f, 1.15f);
    }

    // Velocity packets clamp each component at 3.9. Preserve normal levels and
    // taper extreme command levels toward the wire limit instead of flattening at V.
    private static double scaledSpeed(double speed) {
        if (speed <= 2.5) return speed;
        return 2.5 + 1.39 * (speed - 2.5) / (speed - 1.11);
    }

    private void push(ServerPlayer p) {
        // A fractional final step would brake the player just before vanilla drag takes over.
        Vec3 v = direction.scale(p.onGround() ? Math.min(speed, remaining) : speed);
        if (mode == ShieldFxNet.DASH) {
            p.setDeltaMovement(v.x, p.getDeltaMovement().y, v.z);
            ShieldFxNet.dashVelocity(p, v);
        } else {
            p.resetFallDistance();
            p.setDeltaMovement(v);
            p.hurtMarked = true;
        }
    }

    static void tick(PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer p)) return;
        UUID id = p.getUUID();
        ItemStack stack = ShieldEvents.equipped(p);
        long now = p.level().getGameTime();
        if (!usable(p, stack)) {
            var old = ACTIVE.get(id);
            if (old != null) {
                stop(p);
                if (now >= old.ready && now >= old.nextBounce && now >= old.nextBoost) remove(id);
            }
            return;
        }
        int dash = ShieldSpecialization.IMPACT.level(stack);
        int tide = ShieldSpecialization.TIDE.level(stack);
        int storm = ShieldSpecialization.STORM.level(stack);
        if (dash + tide + storm == 0) {
            stop(p);
            return;
        }
        var m = ACTIVE.computeIfAbsent(id, k -> new SpecialMoves());
        if (m.world != p.level().dimension() || now != m.lastTick + 1
                || m.last != null && p.position().distanceToSqr(m.last) > 100) stop(p);
        m.world = p.level().dimension();
        m.lastTick = now;
        if (m.last == null) m.last = p.position();
        if (storm == 0) m.jumpsLeft = 0;
        else if (p.onGround() && !p.isInWater() && !p.isInLava()) m.jumpsLeft = STORM_JUMPS.at(storm);
        else m.jumpsLeft = Math.min(m.jumpsLeft, STORM_JUMPS.at(storm));
        m.movement = p.position().subtract(m.last);
        m.update(p, now, dash, tide, storm);
        m.last = p.position();
        m.fall = storm > 0 && !p.isFallFlying() ? p.fallDistance : 0;
    }

    private void finish(ServerPlayer p) {
        if (mode != 0) ShieldFxNet.send(p, mode, direction, 0);
        mode = 0;
        swimming = false;
        glideBoost = false;
    }

    private void update(ServerPlayer p, long now, int dash, int tide, int storm) {
        Vec3 delta = p.position().subtract(last);
        boolean water = !p.isFallFlying() && tide > 0 && p.isInWater() && p.isSwimming() && TIDE_SPEED.at(tide) > 0;
        if ((mode == ShieldFxNet.DASH && dash == 0) || (mode == ShieldFxNet.SURGE && tide == 0)) {
            finish(p);
        }
        if (storm > 0 && p.isFallFlying() && !p.isInWater() && !p.isInLava()) {
            // A simultaneous dash must still expire, but do not strike a stomp victim twice.
            if (glideStomp(p, storm, now, delta)) {
                finish(p);
                return;
            }
        } else {
            lastGlideTarget = -1;
            if (storm > 0 && !p.isFallFlying() && now >= nextBounce && delta.y < 0 && !p.isInWater()
                    && Math.max(p.fallDistance, fall - delta.y) > STORM_DROP.get() && stomp(p, storm, now, delta)) {
                finish(p);
                return;
            }
        }
        if (mode != 0 && delta.lengthSqr() > .001) strike(p, now, delta, dash, tide);
        if (mode != 0 && (p.isFallFlying() || glideBoost)) {
            remaining -= delta.length();
            if (!glideBoost || !p.isFallFlying() || now >= expires || remaining < .12 || p.horizontalCollision) finish(p);
            return;
        }
        if (swimming && !water) {
            finish(p);
            return;
        }
        if (water) {
            direction = p.getLookAngle();
            remaining = speed = scaledSpeed(TIDE_SPEED.at(tide));
            if (!swimming || mode != ShieldFxNet.SURGE) {
                swimming = true;
                begin(p, ShieldFxNet.SURGE);
            } else if (now % 4 == 0) ShieldFxNet.send(p, mode, direction, 6);
            push(p);
        } else if (mode != 0) {
            remaining -= Math.max(0, delta.dot(direction));
            if (now >= expires || remaining < .12 || p.horizontalCollision
                    || direction.y > 0 && p.verticalCollision && !p.onGround()) {
                // Leave collision response and residual velocity to the local movement simulation.
                finish(p);
            } else push(p);
        }
    }

    private static boolean target(ServerPlayer p, LivingEntity e) {
        if (e == p || !e.isAlive() || e.isSpectator() || !e.isAttackable() || p.isAlliedTo(e)
                || e instanceof TamableAnimal pet && pet.isTame() || !p.hasLineOfSight(e)) return false;
        if (e instanceof Player other) return !other.isCreative() && p.canHarmPlayer(other);
        return e instanceof Enemy || e instanceof Mob mob && mob.getTarget() == p;
    }

    private void strike(ServerPlayer p, long now, Vec3 delta, int dash, int tide) {
        var box = p.getBoundingBox().expandTowards(delta.reverse()).inflate(.25);
        hits.values().removeIf(t -> t <= now);
        for (var e : p.level().getEntitiesOfClass(LivingEntity.class, box, x -> target(p, x))) {
            AABB expanded = e.getBoundingBox().inflate(.55, p.getBbHeight() / 2 + .2, .55);
            Vec3 end = p.getBoundingBox().getCenter(), start = end.subtract(delta);
            if (!expanded.contains(start) && expanded.clip(start, end).isEmpty()) continue;
            if (hits.putIfAbsent(e.getId(), swimming ? now + TIDE_INTERVAL.get() : expires + 1) != null) continue;
            boolean impact = mode == ShieldFxNet.DASH;
            float damage = (float)(impact ? IMPACT_DAMAGE.at(dash) : TIDE_DAMAGE.at(tide));
            if (damage > 0 && !e.hurt(p.damageSources().playerAttack(p), damage)) continue;
            if (impact) {
                double knockback = IMPACT_KNOCKBACK.at(dash);
                if (knockback > 0) e.knockback(knockback, -direction.x, -direction.z);
                if (!refunded) { ready -= IMPACT_REFUND.get(); refunded = true; }
                ShieldFxNet.send(p, ShieldFxNet.COLLISION, e.getBoundingBox().getCenter().subtract(p.position()), 1);
                ShieldFxNet.send(p, ShieldFxNet.RAM, direction, 1);
            }
        }
    }

    private boolean glideStomp(ServerPlayer p, int level, long now, Vec3 delta) {
        AABB box = p.getBoundingBox();
        if (lastGlideTarget != -1) {
            var previous = p.level().getEntity(lastGlideTarget);
            if (previous == null || !box.intersects(previous.getBoundingBox())) lastGlideTarget = -1;
        }
        if (now < nextBounce) return false;
        // Sweep the full player box, not just a ray, and resolve the first contact.
        Vec3 end = box.getCenter(), start = end.subtract(delta);
        LivingEntity victim = null;
        Vec3 contact = null;
        double nearest = Double.POSITIVE_INFINITY;
        var area = box.expandTowards(delta.reverse()).inflate(1e-5);
        for (var e : p.level().getEntitiesOfClass(LivingEntity.class, area, x -> target(p,x))) {
            if (e.getId() == lastGlideTarget) continue;
            var expanded = e.getBoundingBox().inflate(box.getXsize()*.5 + 1e-5,
                    box.getYsize()*.5 + 1e-5, box.getZsize()*.5 + 1e-5);
            Vec3 point = expanded.contains(start) ? start : expanded.clip(start,end).orElse(null);
            if (point == null) continue;
            double distance = start.distanceToSqr(point);
            if (distance >= nearest) continue;
            nearest = distance;
            contact = point;
            victim = e;
        }
        if (victim == null) return false;
        lastGlideTarget = victim.getId();
        double damage = STORM_DAMAGE.at(level) + STORM_GLIDE_FACTOR.get() * (1 + level) * delta.length();
        bounce(p,level,now,victim,contact,damage,true);
        return true;
    }

    private boolean stomp(ServerPlayer p, int level, long now, Vec3 delta) {
        LivingEntity victim = null;
        double top = -Double.MAX_VALUE;
        var area = p.getBoundingBox().expandTowards(delta.reverse()).inflate(.15);
        for (var e : p.level().getEntitiesOfClass(LivingEntity.class, area, x -> target(p, x))) {
            AABB b = e.getBoundingBox();
            if (b.maxY > last.y + .1 || b.maxY < p.getY() - .1 || b.maxY <= top) continue;
            Vec3 cross = last.add(delta.scale(net.minecraft.util.Mth.clamp((b.maxY - last.y) / delta.y, 0, 1)));
            if (b.inflate(.4).contains(cross.x, b.maxY, cross.z)) { victim = e; top = b.maxY; }
        }
        if (victim == null) return false;
        double drop = Math.max(p.fallDistance, fall - delta.y);
        Vec3 center = new Vec3(p.getX(), top, p.getZ());
        bounce(p,level,now,victim,center,STORM_DAMAGE.at(level) + drop * (1 + level) * STORM_FALL_FACTOR.get(),false);
        return true;
    }

    private void bounce(ServerPlayer p, int level, long now, LivingEntity victim, Vec3 center,
                        double damage, boolean gliding) {
        damage = Math.min(STORM_DAMAGE_CAP.at(level), damage);
        if (damage > 0) victim.hurt(p.damageSources().playerAttack(p), (float)damage);
        double radius = STORM_RADIUS.at(level);
        double knockback = STORM_KNOCKBACK.at(level);
        Vec3 origin = gliding ? center : p.position();
        for (var e : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(origin,origin).inflate(radius),
                x -> (x == victim || x.distanceToSqr(origin) <= radius*radius) && target(p, x))) {
            if (knockback > 0) e.knockback(knockback, origin.x-e.getX(), origin.z-e.getZ());
        }
        jumpsLeft = STORM_JUMPS.at(level);
        if (gliding) nextBoost = now;
        nextBounce = now + STORM_INTERVAL.get();
        p.resetFallDistance();
        if ((gliding || !p.isShiftKeyDown()) && STORM_BOUNCE.get() > 0) {
            double height = ((level+1)*(level+2)*.5 + 2) * STORM_BOUNCE.get();
            Vec3 v = p.getDeltaMovement();
            double y = scaledSpeed(Math.max(0, Math.sqrt(.16*height) + .014*height - .04));
            p.setDeltaMovement(v.x, y, v.z);
            // A boost requested immediately after contact must carry the rebound, not the dive.
            if (gliding) movement = new Vec3(movement.x, y, movement.z);
            ShieldFxNet.jumpVelocity(p, y);
        }
        ShieldFxNet.send(p, ShieldFxNet.STOMP, center.subtract(p.position()), (float)radius);
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1, 1);
    }
}
