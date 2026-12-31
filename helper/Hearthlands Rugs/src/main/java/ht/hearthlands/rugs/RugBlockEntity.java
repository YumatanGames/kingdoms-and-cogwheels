package ht.hearthlands.rugs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Remembers the animal of a rug that lies on the floor or hangs on a wall. */
public class RugBlockEntity extends BlockEntity {
    private CompoundTag animal = new CompoundTag();

    public RugBlockEntity(BlockPos pos, BlockState state) {
        super(HearthlandsRugs.RUG_ENTITY.get(), pos, state);
    }

    public CompoundTag animal() {
        return animal;
    }

    public void setAnimal(CompoundTag animal) {
        this.animal = animal.copy();
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("animal", animal.copy());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        animal = tag.getCompound("animal").copy();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        CustomData data = input.get(HearthlandsRugs.ANIMAL.get());
        if (data != null) {
            animal = data.copyTag();
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (!animal.isEmpty()) {
            builder.set(HearthlandsRugs.ANIMAL.get(), CustomData.of(animal));
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("animal");
    }
}
