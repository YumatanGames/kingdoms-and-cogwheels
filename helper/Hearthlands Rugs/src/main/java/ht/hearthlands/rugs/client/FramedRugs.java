package ht.hearthlands.rugs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import ht.hearthlands.rugs.HearthlandsRugs;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;

/**
 * A rug in an item frame hangs on the wall in its real size, head up, and turns with the frame. MoreCulling and FastItemFrames
 * draw frames in their own way, but all of them begin with the frame's renderer and end with the item's.
 */
public final class FramedRugs {
    private static ItemStack waiting = ItemStack.EMPTY;

    private FramedRugs() {
    }

    /** A frame is drawn next. */
    public static void frame(ItemFrame frame) {
        ItemStack stack = frame.getItem();
        waiting = stack.is(HearthlandsRugs.RUG_ITEM.get()) ? stack : ItemStack.EMPTY;
    }

    /** Whether this item is the one in the frame, and not on a shelf or a table. */
    static boolean take(ItemStack stack) {
        boolean framed = !waiting.isEmpty() && (waiting == stack || ItemStack.isSameItemSameComponents(waiting, stack));
        waiting = ItemStack.EMPTY;
        return framed;
    }

    /** From the place of a framed item, which is drawn at half its size, to the wall. */
    static void hang(PoseStack pose) {
        pose.scale(2, 2, 2);
        pose.mulPose(Axis.XP.rotationDegrees(-90)); // the back of the animal towards the room
        pose.mulPose(Axis.YP.rotationDegrees(180)); // the head up
    }
}
