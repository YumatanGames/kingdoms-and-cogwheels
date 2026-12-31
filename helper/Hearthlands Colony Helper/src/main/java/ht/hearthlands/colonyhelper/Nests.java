package ht.hearthlands.colonyhelper;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.colony.buildings.modules.AnimalHerdingModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.List;

/** The Chicken Farmer empties Farm & Charm's nests and coops in and around the hut. */
final class Nests {
    private static final List<ResourceLocation> KINDS = List.of(ResourceLocation.parse("farm_and_charm:chicken_nest"), ResourceLocation.parse("farm_and_charm:chicken_coop"));
    private static final int AROUND = 8;

    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 200L != 31L || !HelperConfig.NESTS.get()) return;
        ColonyHelper.safely("Chicken nests", () -> {
            for (IColony colony : IColonyManager.getInstance().getColonies(level)) {
                for (ICitizenData data : colony.getCitizenManager().getCitizens()) {
                    IBuilding hut = data.getWorkBuilding();
                    AbstractEntityCitizen citizen = data.getEntity().orElse(null);
                    if (hut == null || citizen == null || !citizen.isAlive() || citizen.getCitizenSleepHandler().isAsleep()) continue;
                    if (hut.getModulesByType(AnimalHerdingModule.class).isEmpty() || !Magnet.herds(hut, "minecraft:chicken", level)) continue;
                    empty(level, hut, citizen);
                }
            }
        });
    }

    private static void empty(ServerLevel level, IBuilding hut, AbstractEntityCitizen citizen) {
        BlockPos a = hut.getCorners().getA();
        BlockPos b = hut.getCorners().getB();
        int x0 = Math.min(a.getX(), b.getX()) - AROUND;
        int x1 = Math.max(a.getX(), b.getX()) + AROUND;
        int z0 = Math.min(a.getZ(), b.getZ()) - AROUND;
        int z1 = Math.max(a.getZ(), b.getZ()) + AROUND;
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity nest : List.copyOf(chunk.getBlockEntities().values())) {
                    BlockPos p = nest.getBlockPos();
                    if (p.getX() < x0 || p.getX() > x1 || p.getZ() < z0 || p.getZ() > z1 || !(nest instanceof Container eggs)) continue;
                    if (!KINDS.contains(BuiltInRegistries.BLOCK.getKey(nest.getBlockState().getBlock()))) continue;
                    for (int i = 0; i < eggs.getContainerSize(); i++) {
                        ItemStack egg = eggs.getItem(i);
                        if (egg.isEmpty()) continue;
                        ItemStack rest = ItemHandlerHelper.insertItem(citizen.getInventoryCitizen(), egg.copy(), false);
                        int taken = egg.getCount() - rest.getCount();
                        if (taken <= 0) return;
                        eggs.removeItem(i, taken);
                        nest.setChanged();
                        level.sendBlockUpdated(p, nest.getBlockState(), nest.getBlockState(), 3);
                    }
                }
            }
        }
    }

    private Nests() {}
}
