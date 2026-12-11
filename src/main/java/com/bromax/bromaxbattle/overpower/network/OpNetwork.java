package com.bromax.bromaxbattle.overpower.network;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.combat.CombatHandler;
import com.bromax.bromaxbattle.combat.GuardHandler;
import com.bromax.bromaxbattle.overpower.combat.OverpowerData;
import com.bromax.bromaxbattle.overpower.combat.OverpowerManager;
import com.bromax.bromaxbattle.overpower.dualwield.DualWield;
import com.bromax.bromaxbattle.overpower.registry.OpRegistries;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

import java.util.function.BiConsumer;

/** BHB's packets: Overpower HUD and Glare, dual wield, the chosen attack variant and the guard. */
public final class OpNetwork {
    private OpNetwork() {}

    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(BromaxBattle.MOD_ID);

    /**
     * Server -> client: the player's own pressure, their target's, and any open Glare window.
     * {@code changed} is false for periodic refreshes (drain), true when a bar actually moved.
     */
    public static final class Hud implements IMessage {
        public float self, target; public int targetId, glareTicksLeft, glareWindow; public boolean glaring, changed;
        public Hud() {}
        Hud(float self, int targetId, float target, int glareTicksLeft, int glareWindow, boolean glaring, boolean changed) {
            this.self = self; this.targetId = targetId; this.target = target; this.glareTicksLeft = glareTicksLeft;
            this.glareWindow = glareWindow; this.glaring = glaring; this.changed = changed;
        }
        @Override public void toBytes(ByteBuf b) {
            b.writeFloat(self); b.writeInt(targetId); b.writeFloat(target); b.writeInt(glareTicksLeft);
            b.writeInt(glareWindow); b.writeBoolean(glaring); b.writeBoolean(changed);
        }
        @Override public void fromBytes(ByteBuf b) {
            self = b.readFloat(); targetId = b.readInt(); target = b.readFloat(); glareTicksLeft = b.readInt();
            glareWindow = b.readInt(); glaring = b.readBoolean(); changed = b.readBoolean();
        }
    }

    /** Server -> clients tracking the player: play the Glare pose, then the thrust after poseTicks. */
    public static final class Glare implements IMessage {
        public int entityId, poseTicks;
        public Glare() {}
        Glare(int entityId, int poseTicks) { this.entityId = entityId; this.poseTicks = poseTicks; }
        @Override public void toBytes(ByteBuf b) { b.writeInt(entityId); b.writeInt(poseTicks); }
        @Override public void fromBytes(ByteBuf b) { entityId = b.readInt(); poseTicks = b.readInt(); }
    }

    /** Server -> clients tracking the attacker: play the off-hand attack animation. */
    public static final class OffhandSwing implements IMessage {
        public int entityId, variant;
        public OffhandSwing() {}
        OffhandSwing(int entityId, int variant) { this.entityId = entityId; this.variant = variant; }
        @Override public void toBytes(ByteBuf b) { b.writeInt(entityId); b.writeInt(variant); }
        @Override public void fromBytes(ByteBuf b) { entityId = b.readInt(); variant = b.readInt(); }
    }

    /** Server -> the player and everyone tracking them: guard raised/lowered, and any cooldown. */
    public static final class GuardState implements IMessage {
        public int entityId, cooldownTicks; public boolean up;
        public GuardState() {}
        public GuardState(int entityId, boolean up, int cooldownTicks) { this.entityId = entityId; this.up = up; this.cooldownTicks = cooldownTicks; }
        @Override public void toBytes(ByteBuf b) { b.writeInt(entityId); b.writeBoolean(up); b.writeInt(cooldownTicks); }
        @Override public void fromBytes(ByteBuf b) { entityId = b.readInt(); up = b.readBoolean(); cooldownTicks = b.readInt(); }
    }

    /** Client -> server: off-hand attack on an entity (-1 = swing at air) with the variant the client played. */
    public static final class OffhandAttack implements IMessage {
        public int targetId, variant;
        public OffhandAttack() {}
        public OffhandAttack(int targetId, int variant) { this.targetId = targetId; this.variant = variant; }
        @Override public void toBytes(ByteBuf b) { b.writeInt(targetId); b.writeInt(variant); }
        @Override public void fromBytes(ByteBuf b) { targetId = b.readInt(); variant = b.readInt(); }
    }

    /** Client -> server: the variant the client chose (and is animating) for its next main-hand attack. */
    public static final class AttackVariant implements IMessage {
        public int variant;
        public AttackVariant() {}
        public AttackVariant(int variant) { this.variant = variant; }
        @Override public void toBytes(ByteBuf b) { b.writeInt(variant); }
        @Override public void fromBytes(ByteBuf b) { variant = b.readInt(); }
    }

    /** Client -> server: the guard key was pressed. */
    public static final class GuardToggle implements IMessage {
        public GuardToggle() {}
        @Override public void toBytes(ByteBuf b) {}
        @Override public void fromBytes(ByteBuf b) {}
    }

    // ---- handlers: client-bound ones go through the proxy, so a server never loads client classes

    public static final class ToClient implements IMessageHandler<IMessage, IMessage> {
        @Override public IMessage onMessage(IMessage msg, MessageContext ctx) {
            BromaxBattle.proxy.handleClientPacket(msg);
            return null;
        }
    }

    private static <T extends IMessage> IMessageHandler<T, IMessage> server(BiConsumer<T, EntityPlayerMP> handler) {
        return (msg, ctx) -> {
            EntityPlayerMP sp = ctx.getServerHandler().player;
            sp.getServerWorld().addScheduledTask(() -> handler.accept(msg, sp));
            return null;
        };
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void register() {
        IMessageHandler toClient = new ToClient();
        CHANNEL.registerMessage(toClient, Hud.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(toClient, Glare.class, 1, Side.CLIENT);
        CHANNEL.registerMessage(toClient, OffhandSwing.class, 2, Side.CLIENT);
        CHANNEL.registerMessage(toClient, GuardState.class, 3, Side.CLIENT);
        CHANNEL.registerMessage(OpNetwork.<OffhandAttack>server((p, sp) -> DualWield.handle(sp, p.targetId, p.variant)),
                OffhandAttack.class, 4, Side.SERVER);
        CHANNEL.registerMessage(OpNetwork.<AttackVariant>server((p, sp) -> CombatHandler.INSTANCE.setChosenVariant(sp.getUniqueID(), p.variant)),
                AttackVariant.class, 5, Side.SERVER);
        CHANNEL.registerMessage(OpNetwork.<GuardToggle>server((p, sp) -> GuardHandler.toggle(sp)),
                GuardToggle.class, 6, Side.SERVER);
    }

    public static void sendToServer(IMessage message) {
        CHANNEL.sendToServer(message);
    }

    public static void sendToPlayer(EntityPlayerMP player, IMessage message) {
        CHANNEL.sendTo(message, player);
    }

    private static void sendToTrackingAndSelf(EntityPlayerMP player, IMessage message) {
        CHANNEL.sendToAllTracking(message, player);
        CHANNEL.sendTo(message, player);
    }

    /** A bar actually changed: sync and bring the HUD up. */
    public static void syncHud(EntityPlayerMP player) {
        syncHud(player, true);
    }

    /** Periodic refresh (drain, window closing): updates the numbers without bringing the HUD up. */
    public static void refreshHud(EntityPlayerMP player) {
        syncHud(player, false);
    }

    private static void syncHud(EntityPlayerMP player, boolean changed) {
        OverpowerData d = OverpowerManager.data(player);
        long now = player.world.getTotalWorldTime();
        d.lastSyncTick = now;
        Entity t = d.hudTargetId >= 0 ? player.world.getEntityByID(d.hudTargetId) : null;
        float tp = 0f;
        if (t instanceof EntityLivingBase && t.isEntityAlive() && OpRegistries.hasData(t)) {
            tp = OpRegistries.data(t).pressure;
        }
        int left = d.glareTargetId >= 0 ? (int) Math.max(0, d.glareUntilTick - now) : 0;
        CHANNEL.sendTo(new Hud(d.pressure, d.hudTargetId, tp, left, d.glareWindowTicks, d.thrustTargetId >= 0, changed), player);
    }

    public static void playGlare(EntityPlayerMP player, int poseTicks) {
        sendToTrackingAndSelf(player, new Glare(player.getEntityId(), poseTicks));
    }

    public static void offhandSwing(EntityPlayerMP player, int variant) {
        CHANNEL.sendToAllTracking(new OffhandSwing(player.getEntityId(), variant), player);
    }

    public static void guardState(EntityPlayerMP player, boolean up, int cooldownTicks) {
        sendToTrackingAndSelf(player, new GuardState(player.getEntityId(), up, cooldownTicks));
    }
}
