package ht.hearthlands.colonyhelper.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Pair;
import ht.hearthlands.colonyhelper.VillagerRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.SetClosestHomeAsWalkTarget;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;
import java.util.stream.Stream;

/** Villagers without a bed don't gather at the beds of colonists in the evening. */
@Mixin(SetClosestHomeAsWalkTarget.class)
public abstract class SetClosestHomeAsWalkTargetMixin {
    @WrapOperation(method = "/^lambda\\$create\\$[0-9]+$/", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/village/poi/PoiManager;findAllWithType(Ljava/util/function/Predicate;Ljava/util/function/Predicate;Lnet/minecraft/core/BlockPos;ILnet/minecraft/world/entity/ai/village/poi/PoiManager$Occupancy;)Ljava/util/stream/Stream;"))
    private static Stream<Pair<Holder<PoiType>, BlockPos>> colonyHelper$skip(PoiManager manager, Predicate<Holder<PoiType>> types, Predicate<BlockPos> where, BlockPos from, int range,
            PoiManager.Occupancy occupancy, Operation<Stream<Pair<Holder<PoiType>, BlockPos>>> original, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) PathfinderMob mob) {
        Predicate<BlockPos> allowed = mob instanceof Villager villager ? pos -> VillagerRules.mayClaim(level, villager, pos) && where.test(pos) : where;
        return original.call(manager, types, allowed, from, range, occupancy);
    }
}
