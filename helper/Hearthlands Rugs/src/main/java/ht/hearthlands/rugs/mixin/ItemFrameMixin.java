package ht.hearthlands.rugs.mixin;

import ht.hearthlands.rugs.HearthlandsRugs;
import ht.hearthlands.rugs.RugItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** A rug is larger than its frame, so it must not disappear as soon as the frame itself is out of view. */
@Mixin(ItemFrame.class)
abstract class ItemFrameMixin extends HangingEntity {
    protected ItemFrameMixin(EntityType<? extends HangingEntity> type, Level level) {
        super(type, level);
    }

    @Shadow
    public abstract ItemStack getItem();

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling();
        return getItem().is(HearthlandsRugs.RUG_ITEM.get()) ? box.inflate(RugItem.reach(getItem())) : box;
    }
}
