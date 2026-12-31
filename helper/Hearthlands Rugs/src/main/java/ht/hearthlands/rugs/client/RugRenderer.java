package ht.hearthlands.rugs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import ht.hearthlands.rugs.RugBlock;
import ht.hearthlands.rugs.RugBlockEntity;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.phys.AABB;

/** Draws a rug on the floor or flying under a chain. */
public class RugRenderer implements BlockEntityRenderer<RugBlockEntity> {
    public RugRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(RugBlockEntity rug, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (rug.getLevel() == null || rug.animal().isEmpty()) {
            return;
        }
        BlockState state = rug.getBlockState();
        float yaw = RotationSegment.convertToDegrees(state.getValue(RugBlock.ROTATION));
        pose.pushPose();
        CompoundTag animal = rug.animal();
        if (state.getValue(RugBlock.PLACE) == RugBlock.Place.HANGING) {
            animal = animal.copy();
            animal.putBoolean("hanging", true); // its own design: a flying body instead of a flat one
            pose.translate(0.5, 0, 0.5); // holds still: more chains can end on its wings, head and tail
            pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        } else {
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        }
        RugMesh mesh = RugMesh.of(animal, rug.getLevel());
        mesh.draw(pose, buffers, reach(mesh) > 1.5f ? spread(rug, 180 - yaw, light) : (x, z) -> light, overlay);
        pose.popPose();
    }

    private static float reach(RugMesh mesh) {
        float[] box = mesh.box();
        return Math.max(Math.max(-box[0], box[3]), Math.max(-box[2], box[5]));
    }

    /** A large rug takes the light of every block it covers; blocks inside a wall do not count. */
    private static RugMesh.Light spread(RugBlockEntity rug, float turn, int middle) {
        Level level = rug.getLevel();
        BlockPos at = rug.getBlockPos();
        float cos = Mth.cos(turn * Mth.DEG_TO_RAD);
        float sin = Mth.sin(turn * Mth.DEG_TO_RAD);
        Int2IntOpenHashMap known = new Int2IntOpenHashMap();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        return (x, z) -> {
            int dx = Mth.floor(0.5f + x * cos + z * sin);
            int dz = Mth.floor(0.5f - x * sin + z * cos);
            int key = (dx + 64) * 128 + dz + 64;
            if (!known.containsKey(key)) {
                pos.set(at.getX() + dx, at.getY(), at.getZ() + dz);
                known.put(key, level.getBlockState(pos).isSolidRender(level, pos) ? middle : LevelRenderer.getLightColor(level, pos));
            }
            return known.get(key);
        };
    }

    @Override
    public AABB getRenderBoundingBox(RugBlockEntity rug) {
        return new AABB(rug.getBlockPos()).inflate(rug.getLevel() == null || rug.animal().isEmpty() ? 2.5 : Math.max(2.5, reach(RugMesh.of(rug.animal(), rug.getLevel())) + 2));
    }

    /** Rugs reach beyond their block, so they stay visible when that block is behind a corner. */
    @Override
    public boolean shouldRenderOffScreen(RugBlockEntity rug) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
