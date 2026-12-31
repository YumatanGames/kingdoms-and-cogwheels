package ht.hearthlands.rugs;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/** The rug as an item; its name says which animal it was. */
public class RugItem extends BlockItem {
    public RugItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        CompoundTag animal = RugAnimals.animal(stack);
        EntityType<?> type = RugAnimals.type(animal);
        if (type == null) {
            return Component.translatable("block.hearthlands_rugs.rug");
        }
        String size = RugSizeRecipe.hasSizes(animal) ? ".size" + RugSizeRecipe.step(animal) : "";
        return Component.translatable("block.hearthlands_rugs.rug.of" + size, type.getDescription());
    }

    /** On a wall a rug needs an item frame, which can also turn it; whoever clicks on the bare wall is told so. */
    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        Direction side = context.getClickedFace();
        if (!result.consumesAction() && side.getAxis().isHorizontal() && context.getPlayer() != null && context.getLevel().isClientSide()) {
            context.getPlayer().displayClientMessage(Component.translatable("block.hearthlands_rugs.rug.needs_frame"), true);
        }
        return result;
    }

    /** How far a rug reaches from its middle, in blocks: animals are at most 4 blocks long, a dragon 17. */
    public static double reach(ItemStack stack) {
        CompoundTag animal = RugAnimals.animal(stack);
        return RugSizeRecipe.hasSizes(animal) ? 12 * RugSizeRecipe.size(animal) : 3;
    }
}
