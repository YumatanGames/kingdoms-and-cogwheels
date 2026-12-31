package ht.hearthlands.kcwmenu.mixin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.SplashManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The pack's own one-liners replace Minecraft's file, so the classic ones are added again from the player's own game.
 * There are far more of those, so the pack's are repeated until about every second line is one of them. This happens in
 * the last step (apply): Let's Do adds its lines at the end of prepare and returns, so nothing after it would run there.
 */
@Mixin(SplashManager.class)
public abstract class SplashManagerMixin {
    @Shadow @Final private List<String> splashes;

    @Inject(method = "apply(Ljava/util/List;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("TAIL"))
    private void kcw$classics(List<String> lines, ResourceManager manager, ProfilerFiller profiler, CallbackInfo ci) {
        var file = Minecraft.getInstance().getVanillaPackResources().getResource(PackType.CLIENT_RESOURCES, ResourceLocation.withDefaultNamespace("texts/splashes.txt"));
        if (file == null || splashes.isEmpty()) {
            return;
        }
        List<String> classics;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.get(), StandardCharsets.UTF_8))) {
            // The game itself leaves this one out too.
            classics = reader.lines().map(String::trim).filter(line -> !line.isEmpty() && line.hashCode() != 125780783).toList();
        } catch (IOException e) {
            return;
        }
        List<String> pack = List.copyOf(splashes);
        for (int i = 1; i < classics.size() / pack.size(); i++) {
            splashes.addAll(pack);
        }
        splashes.addAll(classics);
    }
}
