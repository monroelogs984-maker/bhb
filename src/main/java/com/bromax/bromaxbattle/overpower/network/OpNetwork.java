package com.bromax.bromaxbattle.overpower.network;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.overpower.combat.OverpowerData;
import com.bromax.bromaxbattle.overpower.combat.OverpowerManager;
import com.bromax.bromaxbattle.overpower.dualwield.DualWield;
import com.bromax.bromaxbattle.overpower.registry.OpRegistries;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class OpNetwork {
    private OpNetwork() {}

    /**
     * Server -> client: the player's own pressure, their target's, and any open Glare window.
     * {@code changed} is false for periodic refreshes (drain), true when a hit, block, break or
     * Glare actually moved a bar; only changes bring the bar up.
     */
    public record Hud(float self, int targetId, float target, int glareTicksLeft, int glareWindow, boolean glaring,
                      boolean changed) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(id("hud"));
        // Seven fields: past StreamCodec.composite's six
        public static final StreamCodec<ByteBuf, Hud> CODEC = StreamCodec.of((buf, h) -> {
            buf.writeFloat(h.self());
            ByteBufCodecs.VAR_INT.encode(buf, h.targetId());
            buf.writeFloat(h.target());
            ByteBufCodecs.VAR_INT.encode(buf, h.glareTicksLeft());
            ByteBufCodecs.VAR_INT.encode(buf, h.glareWindow());
            buf.writeBoolean(h.glaring());
            buf.writeBoolean(h.changed());
        }, buf -> new Hud(buf.readFloat(), ByteBufCodecs.VAR_INT.decode(buf), buf.readFloat(),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), buf.readBoolean(), buf.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server -> clients tracking the player: play the Glare pose, then the thrust after poseTicks. */
    public record Glare(int entityId, int poseTicks) implements CustomPacketPayload {
        public static final Type<Glare> TYPE = new Type<>(id("glare"));
        public static final StreamCodec<ByteBuf, Glare> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Glare::entityId, ByteBufCodecs.VAR_INT, Glare::poseTicks, Glare::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client -> server: off-hand attack on an entity (-1 = swing at air) with the variant the client played. */
    public record OffhandAttack(int targetId, int variant) implements CustomPacketPayload {
        public static final Type<OffhandAttack> TYPE = new Type<>(id("offhand_attack"));
        public static final StreamCodec<ByteBuf, OffhandAttack> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OffhandAttack::targetId, ByteBufCodecs.VAR_INT, OffhandAttack::variant, OffhandAttack::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server -> clients tracking the attacker: play the off-hand attack animation. */
    public record OffhandSwing(int entityId, int variant) implements CustomPacketPayload {
        public static final Type<OffhandSwing> TYPE = new Type<>(id("offhand_swing"));
        public static final StreamCodec<ByteBuf, OffhandSwing> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OffhandSwing::entityId, ByteBufCodecs.VAR_INT, OffhandSwing::variant, OffhandSwing::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client -> server: the variant the client chose (and is animating) for its next main-hand attack. */
    public record AttackVariant(int variant) implements CustomPacketPayload {
        public static final Type<AttackVariant> TYPE = new Type<>(id("attack_variant"));
        public static final StreamCodec<ByteBuf, AttackVariant> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, AttackVariant::variant, AttackVariant::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client -> server: the guard key was pressed. */
    public record GuardToggle() implements CustomPacketPayload {
        public static final Type<GuardToggle> TYPE = new Type<>(id("guard_toggle"));
        public static final StreamCodec<ByteBuf, GuardToggle> CODEC = StreamCodec.unit(new GuardToggle());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server -> the player and everyone tracking them: guard raised/lowered, and any cooldown before it can rise again. */
    public record GuardState(int entityId, boolean up, int cooldownTicks) implements CustomPacketPayload {
        public static final Type<GuardState> TYPE = new Type<>(id("guard_state"));
        public static final StreamCodec<ByteBuf, GuardState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, GuardState::entityId, ByteBufCodecs.BOOL, GuardState::up,
                ByteBufCodecs.VAR_INT, GuardState::cooldownTicks, GuardState::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client -> server: the Special Attack key went down (true) or was let go before the special was used (false). */
    public record SpecialCharge(boolean start) implements CustomPacketPayload {
        public static final Type<SpecialCharge> TYPE = new Type<>(id("special_charge"));
        public static final StreamCodec<ByteBuf, SpecialCharge> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, SpecialCharge::start, SpecialCharge::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client -> server: unleash the charged special (slot 0 = A, 1 = B) at the entity under the crosshair (-1: none). */
    public record SpecialUnleash(int slot, int targetId) implements CustomPacketPayload {
        public static final Type<SpecialUnleash> TYPE = new Type<>(id("special_unleash"));
        public static final StreamCodec<ByteBuf, SpecialUnleash> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SpecialUnleash::slot, ByteBufCodecs.VAR_INT, SpecialUnleash::targetId, SpecialUnleash::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server -> everyone tracking a mob: it starts a BHB swing (variant index, length, strike tick). */
    public record MobSwing(int entityId, int variant, int ticks, int hit) implements CustomPacketPayload {
        public static final Type<MobSwing> TYPE = new Type<>(id("mob_swing"));
        public static final StreamCodec<ByteBuf, MobSwing> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, MobSwing::entityId, ByteBufCodecs.VAR_INT, MobSwing::variant,
                ByteBufCodecs.VAR_INT, MobSwing::ticks, ByteBufCodecs.VAR_INT, MobSwing::hit, MobSwing::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server -> the user and everyone tracking them: a special starts. */
    public record SpecialStart(int entityId, String special) implements CustomPacketPayload {
        public static final Type<SpecialStart> TYPE = new Type<>(id("special_start"));
        public static final StreamCodec<ByteBuf, SpecialStart> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SpecialStart::entityId, ByteBufCodecs.STRING_UTF8, SpecialStart::special, SpecialStart::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server -> the user: charge refused or broken (charging false) and ticks of cooldown left out of total. */
    public record SpecialState(boolean charging, int cooldownLeft, int cooldownTotal) implements CustomPacketPayload {
        public static final Type<SpecialState> TYPE = new Type<>(id("special_state"));
        public static final StreamCodec<ByteBuf, SpecialState> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, SpecialState::charging, ByteBufCodecs.VAR_INT, SpecialState::cooldownLeft,
                ByteBufCodecs.VAR_INT, SpecialState::cooldownTotal, SpecialState::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(BromaxBattle.MOD_ID, path);
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(OpNetwork::onRegister);
    }

    private static void onRegister(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("4");
        r.playToClient(Hud.TYPE, Hud.CODEC, (p, ctx) -> ClientHooks.hud(p));
        r.playToClient(Glare.TYPE, Glare.CODEC, (p, ctx) -> ClientHooks.glare(p));
        r.playToClient(OffhandSwing.TYPE, OffhandSwing.CODEC, (p, ctx) -> ClientHooks.offhandSwing(p));
        r.playToServer(OffhandAttack.TYPE, OffhandAttack.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> DualWield.handle((ServerPlayer) ctx.player(), p.targetId(), p.variant())));
        r.playToServer(AttackVariant.TYPE, AttackVariant.CODEC, (p, ctx) -> ctx.enqueueWork(() ->
                com.bromax.bromaxbattle.combat.CombatHandler.INSTANCE.setChosenVariant(ctx.player().getUUID(), p.variant())));
        r.playToServer(GuardToggle.TYPE, GuardToggle.CODEC, (p, ctx) -> ctx.enqueueWork(() ->
                com.bromax.bromaxbattle.combat.GuardHandler.toggle((ServerPlayer) ctx.player())));
        r.playToClient(GuardState.TYPE, GuardState.CODEC, (p, ctx) -> ClientHooks.guard(p));
        r.playToServer(SpecialCharge.TYPE, SpecialCharge.CODEC, (p, ctx) -> ctx.enqueueWork(() ->
                com.bromax.bromaxbattle.special.Specials.onCharge((ServerPlayer) ctx.player(), p.start())));
        r.playToServer(SpecialUnleash.TYPE, SpecialUnleash.CODEC, (p, ctx) -> ctx.enqueueWork(() ->
                com.bromax.bromaxbattle.special.Specials.onUnleash((ServerPlayer) ctx.player(), p.slot(), p.targetId())));
        r.playToClient(SpecialStart.TYPE, SpecialStart.CODEC, (p, ctx) -> ClientHooks.specialStart(p));
        r.playToClient(MobSwing.TYPE, MobSwing.CODEC, (p, ctx) -> ClientHooks.mobSwing(p));
        r.playToClient(SpecialState.TYPE, SpecialState.CODEC, (p, ctx) -> ClientHooks.specialState(p));
    }

    /** A bar actually changed: sync and bring the HUD up. */
    public static void syncHud(ServerPlayer player) {
        syncHud(player, true);
    }

    /** Periodic refresh (drain, window closing): updates the numbers without bringing the HUD up. */
    public static void refreshHud(ServerPlayer player) {
        syncHud(player, false);
    }

    private static void syncHud(ServerPlayer player, boolean changed) {
        OverpowerData d = OverpowerManager.data(player);
        long now = player.level().getGameTime();
        d.lastSyncTick = now;
        Entity t = d.hudTargetId >= 0 ? player.level().getEntity(d.hudTargetId) : null;
        float tp = 0f;
        if (t instanceof LivingEntity living && living.isAlive() && living.hasData(OpRegistries.DATA)) {
            tp = living.getData(OpRegistries.DATA).pressure;
        }
        int left = d.glareTargetId >= 0 ? (int) Math.max(0, d.glareUntilTick - now) : 0;
        PacketDistributor.sendToPlayer(player, new Hud(d.pressure, d.hudTargetId, tp, left, d.glareWindowTicks,
                d.thrustTargetId >= 0, changed));
    }

    public static void playGlare(ServerPlayer player, int poseTicks) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Glare(player.getId(), poseTicks));
    }

    public static void offhandSwing(ServerPlayer player, int variant) {
        PacketDistributor.sendToPlayersTrackingEntity(player, new OffhandSwing(player.getId(), variant));
    }

    public static void guardState(ServerPlayer player, boolean up, int cooldownTicks) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new GuardState(player.getId(), up, cooldownTicks));
    }

    /** Indirection so the dedicated server never loads client classes. */
    private static final class ClientHooks {
        static void hud(Hud p) { com.bromax.bromaxbattle.overpower.client.OverpowerHud.receive(p); }
        static void glare(Glare p) { com.bromax.bromaxbattle.overpower.client.GlareAnimations.play(p.entityId(), p.poseTicks()); }
        static void offhandSwing(OffhandSwing p) { com.bromax.bromaxbattle.overpower.client.DualWieldClient.remoteSwing(p.entityId(), p.variant()); }
        static void specialStart(SpecialStart p) { com.bromax.bromaxbattle.client.special.SpecialClient.start(p.entityId(), p.special()); }
        static void specialState(SpecialState p) { com.bromax.bromaxbattle.client.special.SpecialClient.state(p.charging(), p.cooldownLeft(), p.cooldownTotal()); }
        static void mobSwing(MobSwing p) { com.bromax.bromaxbattle.client.MobAnim.receive(p); }
        static void guard(GuardState p) { com.bromax.bromaxbattle.client.GuardClient.receive(p.entityId(), p.up(), p.cooldownTicks()); }
    }
}
