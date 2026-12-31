package ht.hearthlands.kcwhelper;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * Runs before the game reads its options. On the very first start the pack's options (keys, resource packs) become
 * the player's own; after that they are never touched again, also not by updates of the pack.
 */
public final class FirstStart implements IMixinConfigPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("kcw_helper");

    @Override
    public void onLoad(String mixinPackage) {
        if (FMLLoader.getDist() != Dist.CLIENT) return;
        Path pack = FMLPaths.CONFIGDIR.get().resolve("kingdoms_and_cogwheels_options.txt");
        Path own = FMLPaths.GAMEDIR.get().resolve("options.txt");
        if (Files.exists(own) || !Files.exists(pack)) return;
        try {
            Files.copy(pack, own);
            LOG.info("First start: the pack's keys and resource packs are set");
        } catch (IOException e) {
            LOG.error("The pack's options could not be copied, the game starts with its normal ones", e);
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
