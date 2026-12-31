package ht.hearthlands.kcwhelper.mixin;

import ht.hearthlands.kcwhelper.Towers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Tells {@link Towers} which building is being loaded. */
@Mixin(StructureTemplateManager.class)
public abstract class StructureTemplateManagerMixin {
    @Inject(method = "tryLoad", at = @At("HEAD"))
    private void kcw$start(ResourceLocation id, CallbackInfoReturnable<Optional<StructureTemplate>> cir) {
        Towers.LOADING.set(id.toString());
    }

    @Inject(method = "tryLoad", at = @At("RETURN"))
    private void kcw$end(ResourceLocation id, CallbackInfoReturnable<Optional<StructureTemplate>> cir) {
        Towers.LOADING.remove();
    }
}
