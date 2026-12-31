package ht.hearthlands.kcwhelper;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.fml.ModList;

/**
 * Towers of the Wild Modded has towers with a Waystone on top. The pack has no Waystones mod, so there
 * would be a hole; a Lodestone takes its place while the building is loaded.
 */
public final class Towers {
    /** Name of the building that is being loaded on this thread. */
    public static final ThreadLocal<String> LOADING = new ThreadLocal<>();
    private static final boolean WAYSTONES = ModList.get().isLoaded("waystones");

    private Towers() {
    }

    public static void fix(CompoundTag building) {
        String name = LOADING.get();
        if (WAYSTONES || name == null || !name.startsWith("totw_modded:")) return;
        palette(building.getList("palette", Tag.TAG_COMPOUND));
        for (Tag palette : building.getList("palettes", Tag.TAG_LIST)) palette((ListTag) palette);
    }

    private static void palette(ListTag palette) {
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag block = palette.getCompound(i);
            String id = block.getString("Name");
            if (!id.startsWith("waystones:") || !id.endsWith("waystone")) continue;
            boolean top = block.getCompound("Properties").getString("half").equals("upper");
            CompoundTag instead = new CompoundTag();
            instead.putString("Name", top ? "minecraft:air" : "minecraft:lodestone");
            palette.set(i, instead);
        }
    }
}
