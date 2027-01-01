package com.ruivo.energyshield.network;

import com.ruivo.energyshield.EnergyShieldMod;
import com.ruivo.energyshield.SyncedRules;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import com.ruivo.energyshield.SpecialMoves;

/** 服务端向客户端发送护盾特效状态、数值提示与规则快照。 */
public final class ShieldFxNet {
    public static final byte IDLE = 0, RECHARGE = 1, HIT = 2, BREAK = 3, OFF = 4, STATUS = 5,
            HEAL = 6, THORNS = 7, FADE = 8;

    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(EnergyShieldMod.MOD_ID, "shield"), () -> VERSION,
            VERSION::equals, VERSION::equals);

    private ShieldFxNet() {}

    public static void register() {
        CHANNEL.messageBuilder(Msg.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Msg::write).decoder(Msg::read)
                .consumerMainThread((msg, ctx) -> ShieldFxNetClient.apply(msg)).add();
        CHANNEL.messageBuilder(Rules.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Rules::write).decoder(Rules::read)
                .consumerMainThread((msg, ctx) -> ShieldFxNetClient.applyRules(msg)).add();
        CHANNEL.messageBuilder(Activation.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((msg, buf) -> buf.writeItem(msg.stack)).decoder(buf -> new Activation(buf.readItem()))
                .consumerMainThread((msg, ctx) -> ShieldFxNetClient.activate(msg.stack)).add();
        CHANNEL.messageBuilder(Dash.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder((msg, buf) -> buf.writeByte(msg.keys)).decoder(buf -> new Dash(buf.readUnsignedByte()))
                .consumerMainThread((msg, ctx) -> {
                    var sender = ctx.get().getSender();
                    if (sender != null && !sender.isRemoved() && msg.keys > 0 && msg.keys <= AIR_JUMP)
                        SpecialMoves.request(sender, msg.keys);
                }).add();
    }

    public static final int AIR_JUMP = 16;
    public record Dash(int keys) {}
    public record Activation(ItemStack stack) {}

    public static void sendToServer(Dash dash) { CHANNEL.sendToServer(dash); }

    public static void sendToPlayer(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    private static void tracking(net.minecraft.world.entity.Entity target, Msg msg) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> target), msg);
    }

    public static final byte SURGE = 9, DASH = 10, STOMP = 11, JUMP_VELOCITY = 12, COLLISION = 13, SAVE = 14,
            METER = 15, NOVA = 16, ARC = 17, CHILL = 18, DASH_VELOCITY = 19, ELECTRIC_NOVA = 20, SNAPSHOT = 21,
            STORM_BOOST = 22, RAM = 23, FUSION_LIMIT = 24;

    public static void arc(net.minecraft.world.entity.LivingEntity from, net.minecraft.world.entity.LivingEntity to) {
        var d = to.getBoundingBox().getCenter().subtract(from.getBoundingBox().getCenter());
        tracking(from, new Msg(from.getId(), ARC,
                (float)d.x, (float)d.y, (float)d.z, 1));
    }

    public static void frost(net.minecraft.world.entity.LivingEntity target, int amount, int duration) {
        tracking(target, new Msg(target.getId(), CHILL,
                duration, 0, 0, amount/100f));
    }

    // Send the exact equipped stack only to its owner, never to observers.
    public static void activate(ServerPlayer player, ItemStack stack) {
        sendToPlayer(player, new Activation(stack.copy()));
        send(player, SAVE, Vec3.ZERO, 1);
    }

    public static void dashVelocity(ServerPlayer player, Vec3 v) {
        sendToPlayer(player, new Msg(player.getId(), DASH_VELOCITY, (float)v.x, 0, (float)v.z, 0));
    }

    public static void jumpVelocity(ServerPlayer player, double y) {
        sendToPlayer(player, new Msg(player.getId(), JUMP_VELOCITY, 0, (float)y, 0, 0));
    }

    public static void send(ServerPlayer player, byte kind, Vec3 dir, float power) {
        tracking(player,
                new Msg(player.getId(), kind, (float) dir.x, (float) dir.y, (float) dir.z, power));
    }

    /** 数值提示：x 为当前护盾值，y 为有效上限，z 大于 0.5 表示已破碎。 */
    public static void sendStatus(ServerPlayer player, double current, double max, boolean broken) {
        tracking(player,
                new Msg(player.getId(), STATUS, (float) current, (float) max, broken ? 1f : 0f, 0f));
    }

    /** 规则快照：护盾上限与耐久每级指数，供客户端显示物品提示。 */
    public static void sendRules(ServerPlayer player, double capacity, double unbreakingExponent) {
        sendToPlayer(player, new Rules(capacity, unbreakingExponent));
        sendToPlayer(player, new Msg(player.getId(), FUSION_LIMIT, 0, 0, 0, SyncedRules.fusionLimit(false)));
    }

    public record Msg(int entityId, byte kind, float x, float y, float z, float power) {

        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            buf.writeByte(kind);
            buf.writeFloat(x);
            buf.writeFloat(y);
            buf.writeFloat(z);
            buf.writeFloat(power);
        }

        static Msg read(FriendlyByteBuf buf) {
            return new Msg(buf.readVarInt(), buf.readByte(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
        }
    }

    public record Rules(double capacity, double unbreakingExponent) {

        void write(FriendlyByteBuf buf) {
            buf.writeDouble(capacity);
            buf.writeDouble(unbreakingExponent);
        }

        static Rules read(FriendlyByteBuf buf) {
            return new Rules(buf.readDouble(), buf.readDouble());
        }
    }
}
