package com.saloeater.entity_reset_hp.resethp;

import com.saloeater.entity_reset_hp.EntityResetHP;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class PlayerResetHPProvider implements ICapabilityProvider, INBTSerializable<CompoundTag> {
    public static final ResourceLocation IDENTIFIER = new ResourceLocation(EntityResetHP.MODID, "player_reset_hp");
    public static final Capability<PlayerResetHP> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {});

    private PlayerResetHP resetHP = null;
    private final LazyOptional<PlayerResetHP> optional = LazyOptional.of(this::createResetHP);

    private @NotNull PlayerResetHP createResetHP() {
        if (this.resetHP == null) {
            resetHP = new PlayerResetHP();
        }

        return resetHP;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == CAPABILITY) {
            return optional.cast();
        }

        return LazyOptional.empty();
    }

    @Override
    public CompoundTag serializeNBT() {
        if (resetHP == null) {
            return new CompoundTag();
        }
        var tag = new CompoundTag();
        var mobsHit = resetHP.getMobsThatWereHit();
        var uuids = mobsHit.keySet().toArray();

        for (int i = 0; i < mobsHit.size(); i++) {
            var uuid = uuids[i];
            var timestamp = mobsHit.get(uuid);
            tag.putString("mob_uuid_" + i, uuid.toString());
            tag.putLong("mob_timestamp_" + i, timestamp);
        }
        tag.putInt("size", mobsHit.size());

        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        if (resetHP == null) {
            createResetHP();
        }
        var size = nbt.getInt("size");
        for (int i = 0; i < size; i++) {
            var uuid = nbt.getString("mob_uuid_" + i);
            var timestamp = nbt.getLong("mob_timestamp_" + i);
            resetHP.insertMobThatWasHit(UUID.fromString(uuid), timestamp);
        }
    }
}
