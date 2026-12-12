package com.bromax.bromaxbattle.client.preview;

import com.bromax.bromaxbattle.BromaxBattle;
import com.bromax.bromaxbattle.config.BromaxBattleConfig;
import com.bromax.bromaxbattle.dev.DevWorld;
import com.bromax.bromaxbattle.mobs.MobAttacks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Dev: -Dbhb.mobshot=true. A row of armed mobs swinging at the camera; screenshots/bhb_mob_*.png, then quits. */
@SideOnly(Side.CLIENT)
public final class MobAnimShot {
    private static final int[] SHOTS = {3, 6, 9, 14};
    private final List<EntityLiving> mobs = new ArrayList<>();
    private int ticks, swing = -1, shotAt = -1;
    private String shotName;

    public static void register() {
        if (Boolean.getBoolean("bhb.mobshot")) MinecraftForge.EVENT_BUS.register(new MobAnimShot());
    }

    private static ItemStack item(String id, Item fallback) {
        Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return new ItemStack(it == null ? fallback : it);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        IntegratedServer server = mc.getIntegratedServer();
        if (player == null || server == null) return;
        ticks++;
        if (ticks == 40) server.addScheduledTask(() -> setup(server.getWorld(0), server.getPlayerList().getPlayers().get(0)));
        if (ticks == 45) {
            mc.gameSettings.hideGUI = true;
            mc.gameSettings.thirdPersonView = 0;
            mc.gameSettings.gammaSetting = 16f;
        }
        if (ticks < 60) return;
        int t = ticks - 60, i = t / 30, k = t % 30;
        if (i >= 4) {
            BromaxBattle.LOGGER.info("MOBSHOT done");
            DevWorld.quit();
            return;
        }
        if (k == 0) server.addScheduledTask(() -> {
            EntityPlayerMP target = server.getPlayerList().getPlayers().get(0);
            for (EntityLiving mob : mobs) MobAttacks.intercept(mob, target);
        });
        for (int s : SHOTS) if (k == s + 1) { shotName = "bhb_mob_" + i + "_" + s + ".png"; shotAt = ticks; }
    }

    @SubscribeEvent
    public void onRender(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.END || shotName == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        ScreenShotHelper.saveScreenshot(mc.mcDataDir, shotName, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        shotName = null;
    }

    private void setup(WorldServer level, EntityPlayerMP player) {
        BromaxBattleConfig.setForTest(BromaxBattleConfig.MOB_ATTACKS, true);
        // the row goes where the camera already looks: 7 blocks ahead, across the view
        player.connection.setPlayerLocation(player.posX, player.posY, player.posZ, 0f, 8f);
        double cx = player.posX, cz = player.posZ + 7;
        level.setWorldTime(13200); // dusk: zombies would burn by day
        Object[][] row = {
            {(Function<World, EntityLiving>) EntityWitherSkeleton::new, new ItemStack(Items.STONE_SWORD)},
            {(Function<World, EntityLiving>) EntityZombie::new, item("bromax_melees:iron_longsword", Items.IRON_SWORD)},
            {(Function<World, EntityLiving>) EntityPigZombie::new, new ItemStack(Items.GOLDEN_SWORD)},
            {(Function<World, EntityLiving>) EntityVindicator::new, new ItemStack(Items.IRON_AXE)},
            {(Function<World, EntityLiving>) EntityZombie::new, ItemStack.EMPTY},
        };
        for (int n = 0; n < row.length; n++) {
            @SuppressWarnings("unchecked")
            EntityLiving mob = ((Function<World, EntityLiving>) row[n][0]).apply(level);
            mob.setNoAI(true);
            mob.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, ((ItemStack) row[n][1]).copy());
            mob.setLocationAndAngles(cx + 3.6 - n * 1.8, player.posY, cz, 180f, 0f);
            mob.rotationYawHead = mob.renderYawOffset = 180f;
            if (mob instanceof EntityVindicator) ((EntityVindicator) mob).setAttackTarget(player);
            mob.enablePersistence();
            level.spawnEntity(mob);
            mobs.add(mob);
        }
    }
}
