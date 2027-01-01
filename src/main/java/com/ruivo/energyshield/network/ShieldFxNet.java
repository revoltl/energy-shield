package com.ruivo.energyshield.network;

import com.ruivo.energyshield.EnergyShieldMod;
import com.ruivo.energyshield.SyncedRules;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** 服务端向客户端发送护盾特效状态、数值提示与规则快照。 */
public final class ShieldFxNet {
    public static final byte IDLE = 0, RECHARGE = 1, HIT = 2, BREAK = 3, OFF = 4, STATUS = 5,
            HEAL = 6, THORNS = 7, FADE = 8;

    private static CustomPacketPayload.Type<Msg> type;
    private static CustomPacketPayload.Type<Rules> rulesType;
    private static final StreamCodec<FriendlyByteBuf, Msg> CODEC = StreamCodec.of((buf, msg) -> msg.write(buf), Msg::read);
    private static final StreamCodec<FriendlyByteBuf, Rules> RULES_CODEC = StreamCodec.of((buf, msg) -> msg.write(buf), Rules::read);

    private ShieldFxNet() {}

    public static void register(IEventBus modBus) {
        if (type != null) return;
        type = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(EnergyShieldMod.MOD_ID, "shield_fx"));
        rulesType = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(EnergyShieldMod.MOD_ID, "shield_rules"));
        modBus.addListener(ShieldFxNet::onRegister);
    }

    // Bits 0..3 encode directions. Bit 4 alone requests the storm air jump.
    public static final int AIR_JUMP = 16;
    public record Dash(int keys) implements CustomPacketPayload {
        static final Type<Dash> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EnergyShieldMod.MOD_ID, "dash"));
        static final StreamCodec<FriendlyByteBuf, Dash> CODEC =
                StreamCodec.of((buf, msg) -> buf.writeByte(msg.keys), buf -> new Dash(buf.readUnsignedByte()));
        @Override public Type<Dash> type() { return TYPE; }
    }

    public static final byte SURGE = 9, DASH = 10, STOMP = 11, JUMP_VELOCITY = 12, COLLISION = 13, SAVE = 14,
            METER = 15, NOVA = 16, ARC = 17, CHILL = 18, DASH_VELOCITY = 19, ELECTRIC_NOVA = 20, SNAPSHOT = 21,
            STORM_BOOST = 22, RAM = 23, FUSION_LIMIT = 24;

    public static void arc(net.minecraft.world.entity.LivingEntity from, net.minecraft.world.entity.LivingEntity to) {
        var d = to.getBoundingBox().getCenter().subtract(from.getBoundingBox().getCenter());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(from, new Msg(from.getId(), ARC,
                (float)d.x, (float)d.y, (float)d.z, 1));
    }

    public static void frost(net.minecraft.world.entity.LivingEntity target, int amount, int duration) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(target, new Msg(target.getId(), CHILL,
                duration, 0, 0, amount/100f));
    }

    // Send the exact equipped stack only to its owner, never to observers.
    public record Activation(ItemStack stack) implements CustomPacketPayload {
        static final Type<Activation> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EnergyShieldMod.MOD_ID, "activation"));
        static final StreamCodec<RegistryFriendlyByteBuf, Activation> CODEC =
                ItemStack.STREAM_CODEC.map(Activation::new, Activation::stack);
        @Override public Type<Activation> type() { return TYPE; }
    }

    public static void activate(ServerPlayer player, ItemStack stack) {
        PacketDistributor.sendToPlayer(player, new Activation(stack.copy()));
        send(player, SAVE, Vec3.ZERO, 1);
    }

    public static void dashVelocity(ServerPlayer player, Vec3 v) {
        PacketDistributor.sendToPlayer(player, new Msg(player.getId(), DASH_VELOCITY, (float)v.x, 0, (float)v.z, 0));
    }

    public static void jumpVelocity(ServerPlayer player, double y) {
        PacketDistributor.sendToPlayer(player, new Msg(player.getId(), JUMP_VELOCITY, 0, (float)y, 0, 0));
    }

    private static void onRegister(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Activation.TYPE, Activation.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) ShieldFxNetClient.activate(msg.stack());
        }));
        event.registrar("1").playToServer(Dash.TYPE, Dash.CODEC, (msg, ctx) ->
                ctx.enqueueWork(() -> com.ruivo.energyshield.SpecialMoves.request((ServerPlayer) ctx.player(), msg.keys())));
        event.registrar("1").optional().playToClient(type, CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) ShieldFxNetClient.apply(msg);
        }));
        event.registrar("1").optional().playToClient(rulesType, RULES_CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) ShieldFxNetClient.applyRules(msg);
        }));
    }

    public static void send(ServerPlayer player, byte kind, Vec3 dir, float power) {
        if (type == null) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new Msg(player.getId(), kind, (float) dir.x, (float) dir.y, (float) dir.z, power));
    }

    /** 数值提示：x 为当前护盾值，y 为有效上限，z 大于 0.5 表示已破碎。 */
    public static void sendStatus(ServerPlayer player, double current, double max, boolean broken) {
        if (type == null) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new Msg(player.getId(), STATUS, (float) current, (float) max, broken ? 1f : 0f, 0f));
    }

    /** 规则快照：护盾上限与耐久每级指数，供客户端显示物品提示。 */
    public static void sendRules(ServerPlayer player, double capacity, double unbreakingExponent) {
        if (rulesType == null) return;
        PacketDistributor.sendToPlayer(player, new Rules(capacity, unbreakingExponent));
        PacketDistributor.sendToPlayer(player, new Msg(player.getId(), FUSION_LIMIT, 0, 0, 0, SyncedRules.fusionLimit(false)));
    }

    public record Msg(int entityId, byte kind, float x, float y, float z, float power) implements CustomPacketPayload {
        @Override
        public Type<? extends CustomPacketPayload> type() { return type; }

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

    public record Rules(double capacity, double unbreakingExponent) implements CustomPacketPayload {
        @Override
        public Type<? extends CustomPacketPayload> type() { return rulesType; }

        void write(FriendlyByteBuf buf) {
            buf.writeDouble(capacity);
            buf.writeDouble(unbreakingExponent);
        }

        static Rules read(FriendlyByteBuf buf) {
            return new Rules(buf.readDouble(), buf.readDouble());
        }
    }
}
