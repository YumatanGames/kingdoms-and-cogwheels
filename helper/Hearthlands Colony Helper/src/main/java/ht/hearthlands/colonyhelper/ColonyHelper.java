package ht.hearthlands.colonyhelper;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;

/**
 * Helper mod for Kingdoms & Cogwheels. Most of it listens to events and uses public
 * MineColonies classes; the small mixins are in the mixin package. No new blocks or items and no
 * network messages, so players can join without having it.
 */
@Mod(ColonyHelper.MOD_ID)
public class ColonyHelper {
    public static final String MOD_ID = "hearthlands_colony_helper";
    public static final Logger LOG = LogUtils.getLogger();

    public ColonyHelper(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, HelperConfig.SPEC);
        // Loot modifier types are not checked or sent when a player joins.
        modBus.addListener((RegisterEvent event) -> event.register(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,
                ResourceLocation.fromNamespaceAndPath(MOD_ID, "ancient_tomes"), () -> Tomes.CODEC));

        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Magnet::onLivingDrops);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Magnet::onBlockDrops);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Magnet::onJoin);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, true, Magnet::onPlayerBreaksLog);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Magnet::onPlayerUsesAnimal);
        NeoForge.EVENT_BUS.addListener(Magnet::onServerTick);
        NeoForge.EVENT_BUS.addListener(Magnet::onServerStopped);

        NeoForge.EVENT_BUS.addListener(DangerWatch::onDamage);
        NeoForge.EVENT_BUS.addListener(DangerWatch::onServerTick);
        NeoForge.EVENT_BUS.addListener(DangerWatch::onServerStopped);

        NeoForge.EVENT_BUS.addListener(Smeltables::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(Smeltables::onServerStopped);

        NeoForge.EVENT_BUS.addListener(DayEggs::onEntityTick);
        NeoForge.EVENT_BUS.addListener(NightShelterGoal::onJoin);

        NeoForge.EVENT_BUS.addListener(VillagerRules::onLevelTick);
        NeoForge.EVENT_BUS.addListener(DryFeet::onJoin);
        NeoForge.EVENT_BUS.addListener(DryFeet::onEntityTick);
        NeoForge.EVENT_BUS.addListener(PenFences::onEntityTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PenFences::onJump);
        NeoForge.EVENT_BUS.addListener(PenFences::onServerStopped);
        NeoForge.EVENT_BUS.addListener(VillagerRules::onLogin);
        NeoForge.EVENT_BUS.addListener(VillagerRules::onSetSpawn);
        NeoForge.EVENT_BUS.addListener(VillagerRules::onWakeUp);
        NeoForge.EVENT_BUS.addListener(VillagerRules::onServerStopped);
        NeoForge.EVENT_BUS.addListener(VillagerTalk::onLevelTick);

        NeoForge.EVENT_BUS.addListener(FoodRanks::onServerStarted);
        NeoForge.EVENT_BUS.addListener(FoodRanks::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(FoodRanks::onServerStopped);
        NeoForge.EVENT_BUS.addListener(ResortDrinks::onReload);
        NeoForge.EVENT_BUS.addListener(SameCrops::onReload);
        NeoForge.EVENT_BUS.addListener(SameCrops::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Nests::onLevelTick);

        NeoForge.EVENT_BUS.addListener(LostItems::onToss);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LostItems::onDrops);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LostItems::onExpire);
        NeoForge.EVENT_BUS.addListener(LostItems::onTalk);
        NeoForge.EVENT_BUS.addListener(LostItems::onTrade);
    }

    /** Guards every colony loop: a problem in one helper must never stop the server. */
    static void safely(String what, Runnable action) {
        try {
            action.run();
        } catch (Exception | LinkageError e) {
            LOG.error("{} failed, skipping it this time", what, e);
        }
    }
}
