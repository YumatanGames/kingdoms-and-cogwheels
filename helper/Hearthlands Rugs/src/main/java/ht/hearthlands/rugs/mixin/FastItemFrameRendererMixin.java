package ht.hearthlands.rugs.mixin;

import ht.hearthlands.rugs.HearthlandsRugs;
import ht.hearthlands.rugs.RugItem;
import java.lang.reflect.Method;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** The same as {@link ItemFrameMixin} for the frames of FastItemFrames, which are blocks. */
@Pseudo
@Mixin(targets = "fuzs.fastitemframes.client.renderer.blockentity.ItemFrameBlockRenderer", remap = false)
abstract class FastItemFrameRendererMixin implements BlockEntityRenderer<BlockEntity> {
    @Unique
    private static Method hearthlands$getItem;

    @Override
    public AABB getRenderBoundingBox(BlockEntity frame) {
        AABB box = BlockEntityRenderer.super.getRenderBoundingBox(frame);
        try {
            if (hearthlands$getItem == null) {
                hearthlands$getItem = frame.getClass().getMethod("getItem");
            }
            ItemStack stack = (ItemStack) hearthlands$getItem.invoke(frame);
            return stack.is(HearthlandsRugs.RUG_ITEM.get()) ? box.inflate(RugItem.reach(stack)) : box;
        } catch (ReflectiveOperationException | ClassCastException e) {
            return box;
        }
    }
}
