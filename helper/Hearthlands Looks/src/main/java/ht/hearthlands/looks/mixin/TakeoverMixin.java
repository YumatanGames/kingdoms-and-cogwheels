package ht.hearthlands.looks.mixin;

import ht.hearthlands.looks.Dresser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Somebody who was a man or a woman in this mod before comes back as the same person, not by coin toss. */
@Pseudo
@Mixin(targets = "com.javic.slimpatch.events.VanillaReplacementHandler", remap = false)
public abstract class TakeoverMixin {
    @Redirect(method = "replaceQueuedVillager", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextBoolean()Z"), require = 0)
    private static boolean hearthlandsLooks$samePerson(RandomSource random, ServerLevel level, Villager villager, boolean loadedFromDisk) {
        Boolean man = Dresser.wasMan(villager);
        return man == null ? random.nextBoolean() : man;
    }
}
