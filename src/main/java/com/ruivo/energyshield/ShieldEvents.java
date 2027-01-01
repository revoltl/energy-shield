package com.ruivo.energyshield;

import com.ruivo.energyshield.network.ShieldFxNet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

/** 服务端的护盾结算，并把当前特效状态与数值提示通知给客户端。 */
public final class ShieldEvents {
    private enum Loop { IDLE, RECHARGE }

    private static final Map<ServerPlayer, ItemStack> WORN = new WeakHashMap<>();
    /** 每个佩戴者当前持续播放的特效状态；HIT 与 BREAK 是叠加在它上面的瞬时事件。 */
    private static final Map<UUID, Loop> LOOPS = new HashMap<>();
    /** 本次连续回复的开始时刻（游戏刻），用于计算加速度恢复。受击或破盾时清除。 */
    private static final Map<UUID, Long> REGEN_START = new HashMap<>();
    /** 护盾吸收伤害后给予佩戴者的无敌帧截止时刻（游戏刻），未到期时直接挡下来袭伤害。 */
    private static final Map<UUID, Long> INVULNERABLE_UNTIL = new HashMap<>();
    /**
     * 无来源伤害的默认来袭方向。取正下方，让受击核心落在脚底，冲击环自下而上扫过头顶，
     * 这样不受玩家或相机朝向影响，也表现伤害是从玩家自身出现的。
     */
    private static final Vec3 DEFAULT_IMPACT_DIRECTION = new Vec3(0.0, -1.0, 0.0);

    private ShieldEvents() {}

    static ItemStack equipped(ServerPlayer player) {
        return CuriosApi.getCuriosInventory(player).resolve()
                .flatMap(inv -> inv.findFirstCurio(s -> s.is(EnergyShieldMod.SHIELD.get())))
                .map(SlotResult::stack).orElse(ItemStack.EMPTY);
    }

    private static int rechargeDelayTicks() {
        return (int) Math.max(0, Math.round(ShieldConfig.RECHARGE_DELAY_SECONDS.get() * 20.0));
    }

    private static int breakDelayTicks() {
        return (int) Math.max(0, Math.round(ShieldConfig.BREAK_DELAY_SECONDS.get() * 20.0));
    }

    // ------------------------------------------------------------------ 伤害与弹射物

    // At this point vanilla has applied difficulty and rejected immune hits.
    // Leave overflow to LivingHurtEvent so ordinary blocking and hurt cooldown still apply.
    public static boolean blockHit(ServerPlayer player, DamageSource source, float amount) {
        if (!player.isAlive() || player.isSpectator() || !(amount > 0)) return false;
        if (source.is(DamageTypes.GENERIC_KILL)) return save(player, equipped(player), player.getHealth());
        if (player.getAbilities().invulnerable) return false;
        Long until = INVULNERABLE_UNTIL.get(player.getUUID());
        if (until != null && player.level().getGameTime() < until && !source.is(DamageTypeTags.BYPASSES_COOLDOWN))
            return true;
        ItemStack stack = equipped(player);
        if (stack.isEmpty()) return false;
        if (ElementalShields.immune(player, stack, source)) return true;
        if (absorbedAmount(stack, amount) < amount) return false;
        absorb(player, stack, source, amount, false);
        return true;
    }

    private static double absorbedAmount(ItemStack stack, float amount) {
        return Math.min(ShieldStats.charge(stack), amount * ShieldConfig.ABSORPTION_PERCENT.get() / 100.0);
    }

    static void incoming(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
                || player.getAbilities().invulnerable || event.getSource().is(DamageTypes.GENERIC_KILL)) return;
        ItemStack stack = equipped(player);
        if (stack.isEmpty()) return;
        double absorbed = absorbedAmount(stack, event.getAmount());
        if (!(absorbed > 0)) return;
        DamageSource source = event.getSource();
        if (absorbed >= event.getAmount()) event.setCanceled(true);
        else event.setAmount((float) (event.getAmount() - absorbed));

        absorb(player, stack, source, absorbed, !event.isCanceled());
    }

    private static void absorb(ServerPlayer player, ItemStack stack, DamageSource source, double absorbed, boolean overflow) {
        long now = player.level().getGameTime();
        Vec3 dir = impactDirection(player, source);
        // 保护系：扣盾 = 吸收伤害 × (1 - 适用等级总和 × 系数)，结果为负时转为回复护盾。
        double signedCost = absorbed * ShieldStats.protectionMultiplier(stack, source);

        // 荆棘只反弹近战实体攻击，反射伤害不再触发另一件护盾的荆棘。
        int iFrames = ShieldConfig.INVULNERABILITY_TICKS.get();
        if (iFrames > 0) INVULNERABLE_UNTIL.put(player.getUUID(), now + iFrames);

        LivingEntity thornsTarget = null;
        double thornsDamage = 0.0;
        double thornsRatio = ShieldStats.thornsRatio(stack);
        if (!ElementalShields.reacting() && thornsRatio > 0 && !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypes.THORNS)
                && source.getDirectEntity() instanceof LivingEntity attacker && attacker != player && attacker.isAlive()) {
            thornsTarget = attacker;
            thornsDamage = absorbed * thornsRatio;
        }
        byte hitKind = signedCost < 0 ? ShieldFxNet.HEAL : ShieldFxNet.HIT;
        // Keep the pre-hit balance until armor and resistance have reduced the overflowing hit.
        if (overflow && ShieldStats.charge(stack) > player.getHealth() && ShieldStats.level(stack, Enchantments.INFINITY_ARROWS) > 0) {
            PENDING.put(player, new Payment(source, stack, signedCost, dir, absorbed, hitKind, thornsTarget, thornsDamage));
        } else {
            spend(player, stack, signedCost, dir, absorbed, hitKind, thornsTarget, thornsDamage);
            ElementalShields.absorbed(player, stack, source, absorbed);
        }
    }

    // Forge reports final damage after absorption. Match both victim and source for nested hits.
    private record Payment(DamageSource source, ItemStack stack, double cost, Vec3 dir, double absorbed, byte kind,
                           LivingEntity target, double reflected) {}
    private static final Map<ServerPlayer, Payment> PENDING = new WeakHashMap<>();
    private static final Map<ServerPlayer, Float> BEFORE_DEATH = new WeakHashMap<>();

    // Some integrations call setHealth(0) then die() without creating a damage container.
    public static void healthChange(ServerPlayer player, float next) {
        if (next > 0) BEFORE_DEATH.remove(player);
        else if (player.getHealth() > 0) BEFORE_DEATH.put(player, player.getHealth());
    }

    static void lethal(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Payment payment = PENDING.get(player);
        if (payment != null && payment.source == event.getSource()) PENDING.remove(player);
        else payment = null;
        float hp = player.getHealth();
        if (event.getAmount() >= hp
                && save(player, equipped(player), hp)) {
            event.setAmount(0);
            return;
        }
        if (payment != null) {
            spend(player, payment.stack, payment.cost, payment.dir, payment.absorbed,
                    payment.kind, payment.target, payment.reflected);
            ElementalShields.absorbed(player, payment.stack, event.getSource(), payment.absorbed);
        }
    }

    private static boolean save(ServerPlayer player, ItemStack stack, float hp) {
        if (player.isSpectator() || !(hp > 0) || stack.isEmpty() || ShieldStats.level(stack, Enchantments.INFINITY_ARROWS) == 0
                || !(ShieldStats.charge(stack) > hp)) return false;
        if (player.getHealth() <= 0) player.setHealth(hp);
        spend(player, stack, hp, DEFAULT_IMPACT_DIRECTION, hp, ShieldFxNet.HIT, null, 0);
        ShieldFxNet.activate(player, stack);
        return true;
    }

    static void impact(ProjectileImpactEvent event) {
        if (event.getImpactResult() != ProjectileImpactEvent.ImpactResult.DEFAULT) return;
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer player) || !player.isAlive()
                || player.isSpectator() || player.getAbilities().invulnerable || !ShieldConfig.REFLECT_PROJECTILES.get()) return;
        Projectile shot = event.getProjectile();
        // 不接管玩家自己投出的三叉戟和回旋箭矢。
        if (shot.getOwner() == player || shot instanceof ThrownTrident
                || !(shot instanceof AbstractArrow || shot instanceof Fireball || shot instanceof ShulkerBullet)) return;
        ItemStack stack = equipped(player);
        if (stack.isEmpty()) return;
        double available = ShieldStats.charge(stack);
        double baseCost = ShieldStats.reflectBaseCost(stack);
        double signedCost = baseCost * ShieldStats.reflectCostMultiplier(stack);
        if (available <= 0 || (signedCost > 0 && available < signedCost)) return;
        Entity originalOwner = shot.getOwner();
        if (shot instanceof ShulkerBullet && originalOwner != null) {
            var bullet = new ShulkerBullet(player.level(), player, originalOwner, net.minecraft.core.Direction.Axis.Y);
            bullet.setPos(shot.position());
            if (!player.level().addFreshEntity(bullet)) return;
            shot.discard();
        } else {
            shot.setOwner(player);
            shot.setDeltaMovement(shot.getDeltaMovement().reverse());
            if (shot instanceof Fireball ball) {
                ball.xPower *= -1;
                ball.yPower *= -1;
                ball.zPower *= -1;
            }
        }
        shot.hurtMarked = true;
        event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
        Vec3 d = shot.position().add(0, shot.getBbHeight() * 0.5, 0).subtract(bodyCentre(player));
        Vec3 dir = d.lengthSqr() < 1e-4 ? DEFAULT_IMPACT_DIRECTION : d.normalize();
        spend(player, stack, signedCost, dir, Math.max(baseCost, 0.0), ShieldFxNet.HIT, null, 0.0);
        ElementalShields.reflected(player, stack, originalOwner);
    }

    private static Vec3 bodyCentre(ServerPlayer player) {
        return new Vec3(player.getX(), player.getY() + player.getBbHeight() * 0.52, player.getZ());
    }

    /** 从佩戴者身体中心指向来袭方向的单位向量，用来决定受击特效的落点。 */
    private static Vec3 impactDirection(ServerPlayer player, DamageSource source) {
        Vec3 from = null;
        Entity direct = source.getDirectEntity();
        Entity owner = source.getEntity();
        if (direct != null) from = direct.position().add(0, direct.getBbHeight() * 0.5, 0);
        else if (owner != null) from = owner.position().add(0, owner.getBbHeight() * 0.5, 0);
        else if (source.getSourcePosition() != null) from = source.getSourcePosition();
        if (from == null) return DEFAULT_IMPACT_DIRECTION;
        Vec3 d = from.subtract(bodyCentre(player));
        return d.lengthSqr() < 1e-4 ? DEFAULT_IMPACT_DIRECTION : d.normalize();
    }

    // ------------------------------------------------------------------ 消耗、回复与反疗

    /**
     * signedCost 为正表示扣盾，为负表示回复护盾。fxAmount 只用于决定受击特效强度。
     */
    private static void spend(ServerPlayer player, ItemStack stack, double signedCost, Vec3 dir, double fxAmount, byte hitKind,
                              LivingEntity thornsTarget, double thornsAmount) {
        double current = ShieldStats.charge(stack);
        double max = ShieldStats.capacity(stack);
        double next;
        boolean broken = false;
        if (signedCost > 0) {
            next = Math.max(0.0, current - signedCost);
            broken = next <= 0.0;
        } else {
            next = Math.min(max, current - signedCost);
        }
        boolean full = next >= max;
        long now = player.level().getGameTime();
        int delay = broken ? breakDelayTicks() : rechargeDelayTicks();
        double stored = Math.max(0.0, next);
        ShieldData.update(stack, tag -> {
            if (full) {
                tag.remove(ShieldData.ENERGY);
                tag.remove(ShieldData.READY);
            } else {
                tag.putDouble(ShieldData.ENERGY, stored);
                tag.putLong(ShieldData.READY, now + delay);
            }
        });
        REGEN_START.remove(player.getUUID());

        if (broken) {
            clearFx(player, ShieldFxNet.BREAK, dir);
        } else {
            // 刚挨打的一段时间不会自然回复，护盾切回常驻状态，再叠加受击特效与对应音效。
            if (LOOPS.get(player.getUUID()) == Loop.RECHARGE) setLoop(player, Loop.IDLE);
            float power = (float) net.minecraft.util.Mth.clamp(Math.abs(fxAmount) / Math.max(1.0, max * 0.4), 0.55, 1.0);
            ShieldFxNet.send(player, hitKind, dir, power);
        }

        if (thornsTarget != null && thornsAmount > 0) {
            boolean reflected = thornsTarget.hurt(player.damageSources().thorns(player), (float) thornsAmount);
            if (reflected) {
                ShieldFxNet.send(player, ShieldFxNet.THORNS, Vec3.ZERO, 1f);
                if (ShieldConfig.THORNS_ENERGY_COST_ENABLED.get()) {
                    double after = Math.max(0.0, ShieldStats.charge(stack) - thornsAmount);
                    boolean nowBroken = after <= 0.0 && !broken;
                    ShieldData.update(stack, tag -> {
                        tag.putDouble(ShieldData.ENERGY, after);
                        tag.putLong(ShieldData.READY, now + (after <= 0 ? breakDelayTicks() : rechargeDelayTicks()));
                    });
                    if (nowBroken) {
                        broken = true;
                        clearFx(player, ShieldFxNet.BREAK, dir);
                    }
                }
            }
        }
        sendStatus(player, stack, broken);
    }

    private static void stopRecharge(ServerPlayer player, double current) {
        if (LOOPS.get(player.getUUID()) != Loop.RECHARGE) return;
        if (current > 0) setLoop(player, Loop.IDLE);
        else clearFx(player, ShieldFxNet.OFF, Vec3.ZERO);
    }

    static void recharge(ServerPlayer player, ItemStack stack) {
        long now = player.level().getGameTime();
        if (now % 10 != 0 || !player.isAlive()) return;
        double current = ShieldStats.charge(stack);
        double max = ShieldStats.capacity(stack);
        if (current >= max) {
            REGEN_START.remove(player.getUUID());
            setLoop(player, Loop.IDLE);
            return;
        }
        if (current > 0 && !LOOPS.containsKey(player.getUUID())) setLoop(player, Loop.IDLE);
        if (now < ShieldData.readyAt(stack)) return;

        double perSecond = ShieldConfig.REGEN_MODE.get() == ShieldConfig.RegenMode.PERCENT
                ? max * ShieldConfig.REGEN_PERCENT_PER_SECOND.get() / 100.0
                : ShieldConfig.REGEN_FLAT_PER_SECOND.get();
        perSecond *= ShieldStats.efficiencyMultiplier(stack);
        if (perSecond <= 0) {
            stopRecharge(player, current);
            return;
        }

        long start = REGEN_START.computeIfAbsent(player.getUUID(), k -> now);
        double factor = 1.0;
        if (ShieldConfig.ACCELERATION_ENABLED.get()) {
            double elapsed = (now - start) / 20.0;
            double speedPercent = ShieldConfig.ACCELERATION_START_PERCENT.get()
                    + ShieldConfig.ACCELERATION_RAMP_PER_SECOND.get() * elapsed;
            speedPercent = Math.min(speedPercent, ShieldConfig.ACCELERATION_MAX_PERCENT.get());
            factor = Math.max(0.0, speedPercent / 100.0);
        }
        double updated = Math.min(max, current + perSecond * factor / 2.0);
        // Preserve the ramp clock even when its first step is zero.
        if (!(updated > current)) {
            stopRecharge(player, current);
            return;
        }
        ShieldData.update(stack, tag -> {
            tag.remove(ShieldData.READY);
            if (updated >= max) tag.remove(ShieldData.ENERGY);
            else tag.putDouble(ShieldData.ENERGY, updated);
        });
        if (updated >= max) {
            REGEN_START.remove(player.getUUID());
            setLoop(player, Loop.IDLE);
        } else {
            setLoop(player, Loop.RECHARGE);
        }
        // 每次恢复结算都同步一次数值，客户端才能逐段播放连续回升。
        sendStatus(player, stack, false);
    }

    // ------------------------------------------------------------------ 佩戴生命周期

    // Curios also calls equip callbacks for component updates. Compare the live slot
    // reference on tick so changes to charge alone never reset the recovery timer.
    static void reconcile(ServerPlayer player, ItemStack stack) {
        if (WORN.get(player) != stack) equip(player, stack);
    }

    static void equip(ServerPlayer player, ItemStack stack) {
        if (WORN.put(player,stack) == stack) return;
        SpecialMoves.stop(player);
        ElementalShields.remove(player);
        LOOPS.remove(player.getUUID());
        ShieldFxNet.send(player, ShieldFxNet.OFF, Vec3.ZERO, 0);
        REGEN_START.remove(player.getUUID());
        INVULNERABLE_UNTIL.remove(player.getUUID());
        if (ShieldStats.charge(stack) > 0) setLoop(player, Loop.IDLE);
        sendStatus(player, stack, ShieldStats.charge(stack) <= 0);
    }

    static void unequip(ServerPlayer player) {
        WORN.remove(player);
        ElementalShields.remove(player);
        REGEN_START.remove(player.getUUID());
        INVULNERABLE_UNTIL.remove(player.getUUID());
        clearFx(player, ShieldFxNet.FADE, new Vec3(0, 0.25, 1).normalize());
    }

    static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Float previous = BEFORE_DEATH.remove(player);
            float hp = player.getHealth() > 0 ? player.getHealth() : previous == null ? 0 : previous;
            if (save(player, equipped(player), hp)) {
                event.setCanceled(true);
                return;
            }
            WORN.remove(player);
            ElementalShields.remove(player);
            REGEN_START.remove(player.getUUID());
            INVULNERABLE_UNTIL.remove(player.getUUID());
            clearFx(player, ShieldFxNet.FADE, new Vec3(0, 0.35, 1).normalize());
        }
    }

    static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        WORN.remove(event.getEntity());
        PENDING.remove(event.getEntity());
        BEFORE_DEATH.remove(event.getEntity());
        if (event.getEntity() instanceof ServerPlayer p) ElementalShields.remove(p);
        SpecialMoves.remove(event.getEntity().getUUID());
        LOOPS.remove(event.getEntity().getUUID());
        REGEN_START.remove(event.getEntity().getUUID());
        INVULNERABLE_UNTIL.remove(event.getEntity().getUUID());
    }

    static ShieldFxNet.Msg snapshot(ServerPlayer target) {
        var stack = equipped(target);
        if (stack.isEmpty() || ShieldStats.charge(stack) <= 0)
            return new ShieldFxNet.Msg(target.getId(), ShieldFxNet.OFF, 0,0,0,0);
        return new ShieldFxNet.Msg(target.getId(), ShieldFxNet.SNAPSHOT,
                (float)(ShieldStats.charge(stack)/ShieldStats.capacity(stack)),
                LOOPS.get(target.getUUID()) == Loop.RECHARGE ? 1 : 0,
                ShieldSpecialization.order(stack), 0);
    }

    static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
            ShieldFxNet.sendToPlayer(viewer, snapshot(target));
            var meter = ElementalShields.meterSnapshot(target);
            if (meter != null) ShieldFxNet.sendToPlayer(viewer, meter);
        }
    }

    /** 玩家登录时把规则里物品提示需要的数值发给客户端，多人游戏中提示以服主配置为准。 */
    static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ShieldFxNet.sendRules(player, ShieldConfig.CAPACITY.get(), ShieldConfig.UNBREAKING_EXPONENT_PER_LEVEL.get());
        }
    }

    /** 规则配置重新加载后，把新的上限数值同步给在线玩家；事件可能来自文件监听线程，转到服务端线程发送。 */
    static void configReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == ShieldConfig.SPEC) syncRules();
    }

    public static void syncRules() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        server.execute(() -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                ShieldFxNet.sendRules(player, ShieldConfig.CAPACITY.get(), ShieldConfig.UNBREAKING_EXPONENT_PER_LEVEL.get());
            }
        });
    }

    static void serverStopped(ServerStoppedEvent event) {
        WORN.clear();
        PENDING.clear();
        BEFORE_DEATH.clear();
        SpecialMoves.clear();
        ElementalShields.clear();
        LOOPS.clear();
        REGEN_START.clear();
        INVULNERABLE_UNTIL.clear();
    }

    // ------------------------------------------------------------------ 特效状态与提示

    private static void setLoop(ServerPlayer player, Loop loop) {
        if (LOOPS.get(player.getUUID()) == loop) return;
        LOOPS.put(player.getUUID(), loop);
        ShieldFxNet.send(player, loop == Loop.IDLE ? ShieldFxNet.IDLE : ShieldFxNet.RECHARGE, Vec3.ZERO, 0);
    }

    private static void clearFx(ServerPlayer player, byte kind, Vec3 dir) {
        SpecialMoves.stop(player);
        Loop previous = LOOPS.remove(player.getUUID());
        if (previous != null) ShieldFxNet.send(player, kind, dir, 0);
    }

    private static void sendStatus(ServerPlayer player, ItemStack stack, boolean broken) {
        ShieldFxNet.sendStatus(player, ShieldStats.charge(stack), ShieldStats.capacity(stack), broken);
    }
}
