package ht.hearthlands.rugs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import ht.hearthlands.rugs.RugAnimals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Draws the rug as an item: the same rug, small enough for a slot and with the head towards you. */
public class RugItemRenderer extends BlockEntityWithoutLevelRenderer {
    public RugItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        RugMesh mesh = RugMesh.of(RugAnimals.animal(stack), minecraft.level);
        float[] box = mesh.box();
        float size = Math.max(box[3] - box[0], box[5] - box[2]);
        if (size <= 0) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        if (context == ItemDisplayContext.FIXED) {
            if (FramedRugs.take(stack)) {
                FramedRugs.hang(pose);
                mesh.draw(pose, buffers, (x, z) -> light, overlay);
                pose.popPose();
                return;
            }
            pose.translate(0, 0, -0.4375); // on shelves and the like: small and facing the room
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.scale(1.2f, 1.2f, 1.2f);
        }
        pose.scale(1 / size, 1 / size, 1 / size);
        pose.mulPose(Axis.YP.rotationDegrees(180)); // the head to the front
        mesh.draw(pose, buffers, (x, z) -> light, overlay);
        pose.popPose();
    }
}
