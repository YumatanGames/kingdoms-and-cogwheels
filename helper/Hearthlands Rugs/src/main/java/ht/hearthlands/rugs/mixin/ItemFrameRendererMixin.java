package ht.hearthlands.rugs.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import ht.hearthlands.rugs.client.FramedRugs;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Early, because MoreCulling takes over right after the start. */
@Mixin(value = ItemFrameRenderer.class, priority = 100)
abstract class ItemFrameRendererMixin {
    @Inject(method = "render(Lnet/minecraft/world/entity/decoration/ItemFrame;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void hearthlands$rug(ItemFrame frame, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo info) {
        FramedRugs.frame(frame);
    }
}
