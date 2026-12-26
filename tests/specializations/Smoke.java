package com.ruivo.energyshield;

import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import top.theillusivec4.curios.api.CuriosApi;

final class Smoke {
    static void check(boolean ok, String msg) {
        if (!ok) throw new IllegalStateException(msg);
        System.out.println("PASS " + msg);
    }
    private static void elements(FakePlayer p) {
        var w = p.serverLevel();
        var slots = CuriosApi.getCuriosInventory(p).orElseThrow().getStacksHandler("curio").orElseThrow().getStacks();
        var frost = ShieldSpecialization.FROST.example(w.registryAccess());
        slots.setStackInSlot(0,frost);
        p.setPos(8.5,180,8.5);
        p.baseTick();
        p.setOnGround(true);
        var water = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState();
        var ice = net.minecraft.world.level.block.Blocks.FROSTED_ICE;
        var floor = p.blockPosition().below();
        w.setBlockAndUpdate(floor,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(floor.east(1),water);
        w.setBlockAndUpdate(floor.east(5),water);
        w.setBlockAndUpdate(floor.north(1),water);
        w.setBlockAndUpdate(floor.north(1).above(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        ElementalShields.tick(p,frost);
        check(w.getBlockState(floor.east()).is(ice),"vanilla frosted ice");
        check(w.getBlockTicks().hasScheduledTick(floor.east(),ice),"frosted ice has vanilla melt tick");
        check(!w.getBlockState(floor.east(5)).is(ice) && !w.getBlockState(floor.north()).is(ice),"range and cover");
        check(ElementalShields.immune(p,frost,p.damageSources().hotFloor()),"magma walk");
        check(!ElementalShields.immune(p,frost,p.damageSources().lava()),"lava not immune");
        var boots = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_BOOTS);
        boots.enchant(w.registryAccess().holderOrThrow(Enchantments.FROST_WALKER),2);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,boots);
        p.setPos(9.5,180,8.5);
        ElementalShields.tick(p,frost);
        check(!w.getBlockState(floor.east(5)).is(ice),"boots do not stack radius");
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,net.minecraft.world.item.ItemStack.EMPTY);
        p.setPos(10.5,180,8.5);
        p.setOnGround(false);
        ElementalShields.tick(p,frost);
        check(!w.getBlockState(floor.east(5)).is(ice),"airborne no ice");
        p.setPos(8.5,180,8.5);
        var zombies = new java.util.ArrayList<net.minecraft.world.entity.monster.Zombie>();
        for (int i=0;i<4;i++) {
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(w);
            z.setPos(8.5,180,10+i*1.2);
            w.addFreshEntity(z);
            zombies.add(z);
        }
        var z = zombies.getFirst();
        var melee = p.damageSources().mobAttack(z);
        ElementalShields.absorbed(p,frost,melee,3);
        check(z.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN) && !ElementalShields.frozen(z),"first frost slow");
        ElementalShields.absorbed(p,frost,melee,3);
        check(ElementalShields.frozen(z),"second frost freezes");
        var attack = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(p,
                new net.neoforged.neoforge.common.damagesource.DamageContainer(melee,5));
        ElementalShields.preventAttack(attack);
        check(attack.isCanceled(),"frozen attacker blocked");
        var clock = w.getServer().getWorldData().overworldData();
        clock.setGameTime(w.getGameTime()+119);
        check(ElementalShields.frozen(z),"frost II holds through tick 119");
        ElementalShields.absorbed(p,frost,melee,2);
        clock.setGameTime(w.getGameTime()+1);
        check(!ElementalShields.frozen(z),"thaw at tick 120 without extension");
        ElementalShields.absorbed(p,frost,melee,2);
        check(!ElementalShields.frozen(z),"first hit after thaw starts fresh");
        ElementalShields.absorbed(p,frost,melee,2);
        check(ElementalShields.frozen(z),"immediate refreeze without immunity");
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,frost,tag->tag.putDouble(ShieldData.ENERGY,0));
        ElementalShields.reflected(p,frost,z);
        check(zombies.get(1).getTicksFrozen()>0,"cold wave on break");
        p.setOnGround(true);
        p.setPos(10.5,180,8.5);
        ElementalShields.tick(p,frost);
        check(!w.getBlockState(floor.east(5)).is(ice) && !ElementalShields.immune(p,frost,p.damageSources().hotFloor()),"broken frost disabled");
        p.setPos(8.5,180,8.5);
        var fire = ShieldSpecialization.FLAME.example(w.registryAccess());
        slots.setStackInSlot(0,fire);
        ElementalShields.absorbed(p,fire,melee,2);
        check(z.isOnFire() && z.getHealth()==20,"ignite before threshold");
        ElementalShields.absorbed(p,fire,p.damageSources().lava(),7);
        check(z.getHealth()<20 && zombies.get(3).getHealth()==20,"double heat and radius");
        for(var mob:zombies){mob.setHealth(20);mob.invulnerableTime=0;mob.clearFire();}
        var lightning = ShieldSpecialization.LIGHTNING.example(w.registryAccess());
        slots.setStackInSlot(0,lightning);
        ElementalShields.reflected(p,lightning,z);
        check(z.getHealth()<20 && zombies.get(1).getHealth()==20,"immediate lightning on shooter");
        z.invulnerableTime=0;
        ElementalShields.reflected(p,lightning,z);
        check(zombies.stream().allMatch(e->e.getHealth()<20),"full charge auto nova plus chain");
        for(int i=0;i<4;i++){
            var mob=zombies.get(i);
            mob.setHealth(20); mob.invulnerableTime=0;
            mob.setPos(8.5,180,12.5+4*i);
        }
        ElementalShields.absorbed(p,lightning,p.damageSources().fall(),12);
        check(zombies.stream().filter(e->e.getHealth()<20).count()==3 && zombies.getLast().getHealth()==20,"three chain hits only");
        for(int i=0;i<4;i++) zombies.get(i).setPos(8.5,180,10+i*1.2);
        for(var mob:zombies){mob.setHealth(20);mob.invulnerableTime=0;}
        for(int i=0;i<3;i++){
            var arrow = net.minecraft.world.entity.EntityType.ARROW.create(w);
            arrow.setOwner(z);
            arrow.setPos(p.getX(),p.getEyeY(),p.getZ()+.3);
            arrow.setDeltaMovement(0,0,-1);
            var hit = new net.neoforged.neoforge.event.entity.ProjectileImpactEvent(arrow,new net.minecraft.world.phys.EntityHitResult(p));
            ShieldEvents.impact(hit);
            check(hit.isCanceled() && arrow.getOwner()==p, "arrow reflection "+i);
            if (i==0) check(z.getHealth()<20,"first arrow counter");
        }
        check(z.getHealth()<20 && ShieldStats.charge(lightning)==85,"strike original shooter");
        for(var mob:zombies){mob.setHealth(20);mob.invulnerableTime=0;}
        fire = ShieldSpecialization.FLAME.example(w.registryAccess());
        fire.enchant(w.registryAccess().holderOrThrow(Enchantments.INFINITY),1);
        slots.setStackInSlot(0,fire);
        p.setHealth(12);
        p.kill();
        ElementalShields.absorbed(p,fire,melee,5);
        check(z.getHealth()==20 && ShieldStats.charge(fire)==88,"Infinity does not build heat");
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,fire,tag->tag.putDouble(ShieldData.ENERGY,0));
        ElementalShields.reflected(p,fire,z);
        check(z.getHealth()>15 && z.getHealth()<20,"partial eruption on shield break");
        for(var mob:zombies) mob.discard();
        var testShield=EnergyShieldMod.SHIELD.get().getDefaultInstance();
        testShield.enchant(w.registryAccess().holderOrThrow(Enchantments.THORNS),3);
        slots.setStackInSlot(0,testShield);
        ShieldConfig.THORNS_ENERGY_COST_ENABLED.set(true);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,testShield,tag->tag.putDouble(ShieldData.ENERGY,11));
        ShieldEvents.reconcile(p,testShield);
        var attacker=net.minecraft.world.entity.EntityType.ZOMBIE.create(w);
        attacker.setPos(8,180,10);
        w.addFreshEntity(attacker);
        ShieldEvents.incoming(new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(p,
                new net.neoforged.neoforge.common.damagesource.DamageContainer(p.damageSources().mobAttack(attacker),10)));
        check(ShieldStats.charge(testShield)==0 && ShieldData.readyAt(testShield)-w.getGameTime()==200,"thorns break uses full delay");
        attacker.discard();
        ShieldConfig.THORNS_ENERGY_COST_ENABLED.set(false);
        var fresh=ShieldSpecialization.LIGHTNING.example(w.registryAccess());
        slots.setStackInSlot(0,fresh);
        ShieldEvents.reconcile(p,fresh);
        ElementalShields.reflected(p,fresh,null);
        ShieldEvents.reconcile(p,fresh);
        var sync=ShieldEvents.snapshot(p);
        check(sync.kind()==com.ruivo.energyshield.network.ShieldFxNet.SNAPSHOT && sync.x()==1 && sync.power()==.5f
                && sync.z()==ShieldSpecialization.LIGHTNING.model,"tracking snapshot includes charge, style and meter");
        slots.setStackInSlot(0,testShield);
        ShieldEvents.reconcile(p,testShield);
        check(ShieldEvents.snapshot(p).kind()==com.ruivo.energyshield.network.ShieldFxNet.OFF,"swap to depleted shield");
        slots.setStackInSlot(0,fresh);
        ShieldEvents.reconcile(p,fresh);
        check(ShieldEvents.snapshot(p).power()==0,"swap resets stored lightning");
        var crowd=new java.util.ArrayList<net.minecraft.world.entity.monster.Zombie>();
        for(int i=0;i<100;i++){
            var enemy=net.minecraft.world.entity.EntityType.ZOMBIE.create(w);
            enemy.setPos(6+i%10*.5,180,6+i/10*.5);
            w.addFreshEntity(enemy);
            crowd.add(enemy);
        }
        ElementalShields.absorbed(p,fresh,p.damageSources().fall(),12);
        check(crowd.stream().allMatch(e->e.getHealth()>13 && e.getHealth()<20),"100 targets all hit by one nova");
        crowd.forEach(e->e.discard());
        var extreme=EnergyShieldMod.SHIELD.get().getDefaultInstance();
        extreme.enchant(w.registryAccess().holderOrThrow(Enchantments.UNBREAKING),255);
        ShieldConfig.UNBREAKING_EXPONENT_PER_LEVEL.set(2.0);
        double limit=ShieldStats.capacity(extreme);
        check(Float.isFinite((float)limit) && limit-1<limit && limit>100,"extreme capacity remains spendable");
        ShieldConfig.UNBREAKING_EXPONENT_PER_LEVEL.set(.1);
        ShieldEvents.unequip(p);
        ElementalShields.remove(p);
    }
    static void run(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        var server = event.getServer();
        try {
            var w = server.overworld();
            // The standard FakePlayer ignores every damage source and has an empty die().
            var p = new FakePlayer(w, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"ShieldTest")) {
                @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) {
                    return false;
                }
                @Override public void die(net.minecraft.world.damagesource.DamageSource source) {
                    net.neoforged.neoforge.common.CommonHooks.onLivingDeath(this,source);
                }
            };
            p.setPos(0, 200, 0);
            var stack = EnergyShieldMod.SHIELD.get().getDefaultInstance();
            for (var k : java.util.List.of(Enchantments.PUNCH,Enchantments.RIPTIDE,Enchantments.WIND_BURST,
                    Enchantments.FIRE_ASPECT,Enchantments.FROST_WALKER,Enchantments.CHANNELING)) {
                var h = w.registryAccess().holderOrThrow(k);
                check(stack.supportsEnchantment(h), k.location().toString());
                stack.enchant(h,5);
                check(ShieldStats.level(stack,k)==5,"level V");
            }
            check(ShieldSpecialization.resolve(stack)==ShieldSpecialization.IMPACT, "multi-enchant priority");
            for (var type : ShieldSpecialization.values()) {
                var example = type.example(w.registryAccess());
                check(ShieldSpecialization.resolve(example) == type, "variant " + type);
                check(ShieldSpecialization.fromModel(type.model)==type, "renderer " + type);
                check(example.getHoverName().getStyle().getColor().getValue()==type.nameColor, "color " + type);
                check(!example.hasFoil(), "unobstructed animated icon " + type);
                example.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                        net.minecraft.network.chat.Component.literal("custom"));
                check(example.getHoverName().getString().equals("custom"), "renaming " + type);
                if (type.key != null) check(ShieldStats.level(example,type.key)==w.registryAccess().holderOrThrow(type.key).value().getMaxLevel(),"max level");
            }
            var anvil = new net.minecraft.world.inventory.AnvilMenu(1,p.getInventory());
            anvil.getSlot(0).set(ShieldSpecialization.IMPACT.example(w.registryAccess()));
            anvil.getSlot(1).set(ShieldSpecialization.STORM.example(w.registryAccess()));
            anvil.createResult();
            check(anvil.getSlot(2).getItem().isEmpty(),"anvil exclusivity");
            var book = net.minecraft.world.item.EnchantedBookItem.createForEnchantment(
                    new net.minecraft.world.item.enchantment.EnchantmentInstance(w.registryAccess().holderOrThrow(Enchantments.RIPTIDE), 1));
            anvil.getSlot(1).set(book);
            anvil.createResult();
            check(anvil.getSlot(2).getItem().isEmpty(), "reject conflicting book");
            anvil.getSlot(0).set(ShieldSpecialization.NORMAL.example(w.registryAccess()));
            anvil.createResult();
            check(ShieldSpecialization.resolve(anvil.getSlot(2).getItem())==ShieldSpecialization.TIDE, "accept book on plain shield");
            var random = net.minecraft.util.RandomSource.create(2301L);
            int rolls = 0;
            for (int i=0; i<300; i++) {
                var choices = net.minecraft.world.item.enchantment.EnchantmentHelper.selectEnchantment(random,
                        ShieldSpecialization.NORMAL.example(w.registryAccess()), 30,
                        java.util.stream.Stream.of(Enchantments.PUNCH, Enchantments.FIRE_ASPECT,
                                Enchantments.RIPTIDE, Enchantments.CHANNELING, Enchantments.WIND_BURST,
                                Enchantments.FROST_WALKER).map(k -> w.registryAccess().holderOrThrow(k)));
                if (!choices.isEmpty()) rolls++;
                if (choices.size()>1) throw new IllegalStateException("conflicting table roll");
            }
            check(rolls>0,"table exclusivity");
            var inv = CuriosApi.getCuriosInventory(p).orElseThrow();
            inv.getStacksHandler("curio").orElseThrow().getStacks().setStackInSlot(0,stack);
            check(!ShieldEvents.equipped(p).isEmpty(),"Curios equipped");
            var tick = new PlayerTickEvent.Post(p);
            SpecialMoves.tick(tick);
            SpecialMoves.request(p,1);
            check(p.getDeltaMovement().z > 2.39,"punch V");
            SpecialMoves.request(p,2);
            check(p.getDeltaMovement().z > 2.39,"cooldown");
            var mob = net.minecraft.world.entity.EntityType.ZOMBIE.create(w);
            mob.setPos(0,200,1);
            w.addFreshEntity(mob);
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+1);
            p.setPos(0,200,2.4);
            SpecialMoves.tick(tick);
            check(mob.getHealth()<20,"swept impact");
            p.setOnGround(false);
            p.setDeltaMovement(0,-.25,2.4);
            for (double z : new double[]{5,7.4,9.8,11.8,14.2}) {
                server.getWorldData().overworldData().setGameTime(w.getGameTime()+1);
                p.setPos(0,200,z);
                SpecialMoves.tick(tick);
                check(p.getDeltaMovement().z>2.39 && p.getDeltaMovement().y==-.25,"air dash carry "+z);
            }
            p.setPos(0,200,2.4);
            SpecialMoves.stop(p);
            p.startFallFlying();
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+30);
            SpecialMoves.tick(tick);
            p.setDeltaMovement(0,-.1,.5);
            SpecialMoves.request(p,1);
            check(p.isFallFlying() && p.getDeltaMovement().z>.5,"impact glide boost");
            p.stopFallFlying();
            SpecialMoves.stop(p);
            stack = EnergyShieldMod.SHIELD.get().getDefaultInstance();
            stack.enchant(w.registryAccess().holderOrThrow(Enchantments.WIND_BURST),5);
            inv.getStacksHandler("curio").orElseThrow().getStacks().setStackInSlot(0,stack);
            int jump = com.ruivo.energyshield.network.ShieldFxNet.AIR_JUMP;
            p.setOnGround(true);
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+1);
            SpecialMoves.tick(tick);
            p.setDeltaMovement(.2,0,.3);
            SpecialMoves.request(p,jump);
            check(p.getDeltaMovement().y==0,"reject grounded air jump");
            p.setOnGround(false);
            p.fallDistance=4;
            SpecialMoves.request(p,jump);
            check(p.getDeltaMovement().y==.75 && p.getDeltaMovement().x==.2 && p.fallDistance==0,"storm jump V");
            for (int i=2; i<=5; i++) {
                p.setDeltaMovement(0,0,0);
                SpecialMoves.request(p,jump);
                check(p.getDeltaMovement().y==.75, "extra jump " + i);
            }
            p.setDeltaMovement(0,0,0);
            SpecialMoves.request(p,jump);
            check(p.getDeltaMovement().y==0,"reject sixth air jump");
            p.setOnGround(true);
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+1);
            SpecialMoves.tick(tick);
            p.setOnGround(false);
            SpecialMoves.request(p,jump);
            check(p.getDeltaMovement().y==.75,"recharge on landing");
            for (int i=2; i<=5; i++) SpecialMoves.request(p,jump);
            p.setPos(0,204,1);
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+1);
            SpecialMoves.tick(tick);
            p.fallDistance=3;
            p.setPos(0,201.8,1);
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+1);
            SpecialMoves.tick(tick);
            check(p.getDeltaMovement().y>1.8 && p.fallDistance==0,"wind bounce V");
            p.setDeltaMovement(0,0,0);
            SpecialMoves.request(p,jump);
            check(p.getDeltaMovement().y==.75,"bounce restores jumps");
            for(int i=1;i<5;i++) SpecialMoves.request(p,jump);
            p.setDeltaMovement(0,0,0);
            SpecialMoves.request(p,jump);
            check(p.getDeltaMovement().y==0,"bounce refill capped at level");
            SpecialMoves.stop(p);
            stack = EnergyShieldMod.SHIELD.get().getDefaultInstance();
            stack.enchant(w.registryAccess().holderOrThrow(Enchantments.RIPTIDE),5);
            inv.getStacksHandler("curio").orElseThrow().getStacks().setStackInSlot(0,stack);
            p.setPos(0,280,0);
            w.setWeatherParameters(0,6000,true,false);
            w.setRainLevel(1);
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+30);
            SpecialMoves.tick(tick);
            p.setXRot(-60);
            check(w.isRainingAt(p.blockPosition().above()),"rain exposure");
            SpecialMoves.request(p,1);
            check(p.getDeltaMovement().y>2.8,"rain launch V");
            var launch = p.getDeltaMovement();
            for (int i=0;i<8;i++) {
                server.getWorldData().overworldData().setGameTime(w.getGameTime()+1);
                p.setPos(p.position().add(launch));
                SpecialMoves.tick(tick);
            }
            check(p.getDeltaMovement().distanceTo(launch)<.001,"rain carry after surge");
            SpecialMoves.stop(p);
            p.startFallFlying();
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+30);
            SpecialMoves.tick(tick);
            p.setDeltaMovement(.25,0,.3);
            SpecialMoves.request(p,1);
            check(p.isFallFlying() && p.getDeltaMovement().y>0 && Math.abs(p.getDeltaMovement().x-.25)<.001,"tide glide boost " + p.getDeltaMovement());
            var boosted = p.getDeltaMovement();
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+1);
            SpecialMoves.tick(tick);
            check(p.getDeltaMovement().equals(boosted),"keep glide momentum");
            p.stopFallFlying();
            SpecialMoves.stop(p);
            p.setPos(3.5,220,3.5);
            w.setBlockAndUpdate(p.blockPosition(),net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            w.setBlockAndUpdate(p.blockPosition().above(),net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            p.baseTick();
            p.setSwimming(true);
            p.setXRot(0);
            check(p.isInWater() && p.isSwimming(),"swim condition");
            for(int i=0;i<5;i++) {
                server.getWorldData().overworldData().setGameTime(w.getGameTime()+1);
                p.setDeltaMovement(0,0,0);
                SpecialMoves.tick(tick);
                check(p.getDeltaMovement().z>1.79,"swim propulsion");
            }
            p.setSwimming(false);
            p.setDeltaMovement(0,0,0);
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+1);
            SpecialMoves.tick(tick);
            check(p.getDeltaMovement().length()==0,"swim exit");
            var shield=ShieldEvents.equipped(p);
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,shield, tag -> tag.putDouble(ShieldData.ENERGY,0));
            p.setSwimming(true);
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+30);
            SpecialMoves.tick(tick);
            SpecialMoves.request(p,1);
            check(p.getDeltaMovement().length()==0,"broken shield");
            stack = ShieldSpecialization.NORMAL.example(w.registryAccess());
            elements(p);
            var infinity = w.registryAccess().holderOrThrow(Enchantments.INFINITY);
            check(stack.supportsEnchantment(infinity), "infinity allowed");
            stack.enchant(infinity, 1);
            check(!stack.hasFoil() && ShieldSpecialization.resolve(stack)==ShieldSpecialization.NORMAL, "plain enchanted shield no foil");
            inv.getStacksHandler("curio").orElseThrow().getStacks().setStackInSlot(0,stack);
            p.setSwimming(false);
            p.getAbilities().invulnerable=false;
            p.setHealth(12);
            stack = ShieldEvents.equipped(p);
            p.kill();
            check(p.isAlive() && p.getHealth()==12 && ShieldStats.charge(stack)==88, "kill saves 12 hp, costs 12: "+p.getHealth()+" / "+ShieldStats.charge(stack));
            p.kill();
            check(p.getHealth()==12 && ShieldStats.charge(stack)==76 && p.getActiveEffects().isEmpty(), "repeat kill, no buffs");
            p.setHealth(0);
            p.die(p.damageSources().generic());
            check(p.getHealth()==12 && ShieldStats.charge(stack)==64,"direct death");
            p.invulnerableTime=0;
            // This fake player is still spawn-protected. Void damage bypasses that protection.
            p.hurt(p.damageSources().fellOutOfWorld(),1000);
            check(p.getHealth()==12 && ShieldStats.charge(stack)==52,"lethal overflow costs once: "+p.getHealth()+" / "+ShieldStats.charge(stack));
            p.invulnerableTime=0;
            server.getWorldData().overworldData().setGameTime(w.getGameTime()+30);
            p.hurt(p.damageSources().fellOutOfWorld(),4);
            check(p.getHealth()==12 && ShieldStats.charge(stack)==48,"ordinary shield absorption");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,stack, tag -> tag.putDouble(ShieldData.ENERGY,12));
            var kill = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(p,
                    new net.neoforged.neoforge.common.damagesource.DamageContainer(p.damageSources().genericKill(), Float.MAX_VALUE));
            ShieldEvents.incoming(kill);
            check(!kill.isCanceled() && ShieldStats.charge(stack)==12, "strict threshold");
            p.invulnerableTime=0;
            p.kill();
            check(!p.isAlive(), "equal charge cannot stop kill");
            System.out.println("SMOKE COMPLETE");
        } catch(Throwable ex) { ex.printStackTrace(); }
        finally { server.halt(false); }
    }
}