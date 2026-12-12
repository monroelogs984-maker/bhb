package com.bromax.bromaxbattle.overpower.network;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.overpower.combat.OverpowerData;
import com.bromax.bromaxbattle.overpower.combat.OverpowerManager;
import com.bromax.bromaxbattle.overpower.dualwield.DualWield;
import com.bromax.bromaxbattle.overpower.registry.OpRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

public final class OpNetwork {
    private OpNetwork() {}

    private static final String VERSION = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(BromaxBattle.MOD_ID, "overpower"), () -> VERSION, VERSION::equals, VERSION::equals);

    /**
     * Server -> client: the player's own pressure, their target's, and any open Glare window.
     * {@code changed} is false for periodic refreshes (drain), true when a hit, block, break or
     * Glare actually moved a bar; only changes bring the bar up.
     */
    public record Hud(float self, int targetId, float target, int glareTicksLeft, int glareWindow, boolean glaring,
                      boolean changed) {}
    /** Server -> clients tracking the player: play the Glare pose, then the thrust after poseTicks. */
    public record Glare(int entityId, int poseTicks) {}
    /** Client -> server: off-hand attack on an entity (-1 = swing at air) with the variant the client played. */
    public record OffhandAttack(int targetId, int variant) {}
    /** Server -> clients tracking the attacker: play the off-hand attack animation. */
    public record OffhandSwing(int entityId, int variant) {}
    /** Client -> server: the variant the client chose (and is animating) for its next main-hand attack. */
    public record AttackVariant(int variant) {}
    /** Client -> server: the guard key was pressed. */
    public record GuardToggle() {}
    /** Server -> the player and everyone tracking them: guard raised/lowered, and any cooldown before it can rise again. */
    public record GuardState(int entityId, boolean up, int cooldownTicks) {}
    /** Client -> server: the Special Attack key went down (true) or was let go before the special was used (false). */
    public record SpecialCharge(boolean start) {}
    /** Client -> server: unleash the charged special (slot 0 = A, 1 = B) at the entity under the crosshair (-1: none). */
    public record SpecialUnleash(int slot, int targetId) {}
    /** Server -> the user and everyone tracking them: a special starts. */
    public record SpecialStart(int entityId, String special) {}
    /** Server -> the user: charge refused or broken (charging false) and ticks of cooldown left out of total. */
    public record SpecialState(boolean charging, int cooldownLeft, int cooldownTotal) {}
    /** Server -> everyone tracking a mob: it starts a BHB swing (variant index, length, strike tick). */
    public record MobSwing(int entityId, int variant, int ticks, int hit) {}

    public static void register() {
        client(0, Hud.class, (h, b) -> {
            b.writeFloat(h.self()); b.writeVarInt(h.targetId()); b.writeFloat(h.target());
            b.writeVarInt(h.glareTicksLeft()); b.writeVarInt(h.glareWindow()); b.writeBoolean(h.glaring()); b.writeBoolean(h.changed());
        }, b -> new Hud(b.readFloat(), b.readVarInt(), b.readFloat(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readBoolean()),
                p -> ClientHooks.hud(p));
        client(1, Glare.class, (g, b) -> { b.writeVarInt(g.entityId()); b.writeVarInt(g.poseTicks()); },
                b -> new Glare(b.readVarInt(), b.readVarInt()), p -> ClientHooks.glare(p));
        client(2, OffhandSwing.class, (g, b) -> { b.writeVarInt(g.entityId()); b.writeVarInt(g.variant()); },
                b -> new OffhandSwing(b.readVarInt(), b.readVarInt()), p -> ClientHooks.offhandSwing(p));
        client(3, GuardState.class, (g, b) -> { b.writeVarInt(g.entityId()); b.writeBoolean(g.up()); b.writeVarInt(g.cooldownTicks()); },
                b -> new GuardState(b.readVarInt(), b.readBoolean(), b.readVarInt()), p -> ClientHooks.guard(p));
        server(4, OffhandAttack.class, (g, b) -> { b.writeVarInt(g.targetId()); b.writeVarInt(g.variant()); },
                b -> new OffhandAttack(b.readVarInt(), b.readVarInt()), (p, sp) -> DualWield.handle(sp, p.targetId(), p.variant()));
        server(5, AttackVariant.class, (g, b) -> b.writeVarInt(g.variant()), b -> new AttackVariant(b.readVarInt()),
                (p, sp) -> com.bromax.bromaxbattle.combat.CombatHandler.INSTANCE.setChosenVariant(sp.getUUID(), p.variant()));
        server(6, GuardToggle.class, (g, b) -> {}, b -> new GuardToggle(),
                (p, sp) -> com.bromax.bromaxbattle.combat.GuardHandler.toggle(sp));
        server(7, SpecialCharge.class, (g, b) -> b.writeBoolean(g.start()), b -> new SpecialCharge(b.readBoolean()),
                (p, sp) -> com.bromax.bromaxbattle.special.Specials.onCharge(sp, p.start()));
        server(8, SpecialUnleash.class, (g, b) -> { b.writeVarInt(g.slot()); b.writeVarInt(g.targetId()); },
                b -> new SpecialUnleash(b.readVarInt(), b.readVarInt()),
                (p, sp) -> com.bromax.bromaxbattle.special.Specials.onUnleash(sp, p.slot(), p.targetId()));
        client(9, SpecialStart.class, (g, b) -> { b.writeVarInt(g.entityId()); b.writeUtf(g.special()); },
                b -> new SpecialStart(b.readVarInt(), b.readUtf()), p -> ClientHooks.specialStart(p));
        client(10, SpecialState.class, (g, b) -> { b.writeBoolean(g.charging()); b.writeVarInt(g.cooldownLeft()); b.writeVarInt(g.cooldownTotal()); },
                b -> new SpecialState(b.readBoolean(), b.readVarInt(), b.readVarInt()), p -> ClientHooks.specialState(p));
        client(11, MobSwing.class, (g, b) -> { b.writeVarInt(g.entityId()); b.writeVarInt(g.variant()); b.writeVarInt(g.ticks()); b.writeVarInt(g.hit()); },
                b -> new MobSwing(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()), p -> ClientHooks.mobSwing(p));
    }

    private static <T> void client(int id, Class<T> type, BiConsumer<T, FriendlyByteBuf> enc, Function<FriendlyByteBuf, T> dec,
                                   java.util.function.Consumer<T> handler) {
        CHANNEL.registerMessage(id, type, enc, dec, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> handler.accept(msg));
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static <T> void server(int id, Class<T> type, BiConsumer<T, FriendlyByteBuf> enc, Function<FriendlyByteBuf, T> dec,
                                   BiConsumer<T, ServerPlayer> handler) {
        CHANNEL.registerMessage(id, type, enc, dec, (T msg, Supplier<NetworkEvent.Context> ctx) -> {
            ServerPlayer sp = ctx.get().getSender();
            if (sp != null) ctx.get().enqueueWork(() -> handler.accept(msg, sp));
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    /** To everyone tracking the entity (not the entity itself). */
    public static void sendToTracking(Entity entity, Object message) {
        send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }

    /** To everyone tracking the entity, and the entity itself if it is a player. */
    public static void sendToTrackingAndSelf(Entity entity, Object message) {
        send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), message);
    }

    public static void sendToPlayer(ServerPlayer player, Object message) {
        send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    private static void send(PacketDistributor.PacketTarget target, Object message) {
        CHANNEL.send(target, message);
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
        if (t instanceof LivingEntity living && living.isAlive() && OpRegistries.hasData(living)) {
            tp = OpRegistries.data(living).pressure;
        }
        int left = d.glareTargetId >= 0 ? (int) Math.max(0, d.glareUntilTick - now) : 0;
        send(PacketDistributor.PLAYER.with(() -> player), new Hud(d.pressure, d.hudTargetId, tp, left, d.glareWindowTicks,
                d.thrustTargetId >= 0, changed));
    }

    public static void playGlare(ServerPlayer player, int poseTicks) {
        send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new Glare(player.getId(), poseTicks));
    }

    public static void offhandSwing(ServerPlayer player, int variant) {
        send(PacketDistributor.TRACKING_ENTITY.with(() -> player), new OffhandSwing(player.getId(), variant));
    }

    public static void guardState(ServerPlayer player, boolean up, int cooldownTicks) {
        send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new GuardState(player.getId(), up, cooldownTicks));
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
