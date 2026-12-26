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
            check(p.getDeltaMovement().y==0,"bounce does not restore jump");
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