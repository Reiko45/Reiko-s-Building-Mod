package com.reiko.building.registry;

import com.reiko.building.BuildingMod;
import com.reiko.building.fixture.SeatEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, BuildingMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<SeatEntity>> SEAT = TYPES.register("seat", () -> EntityType.Builder
            .<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(0.2F, 0.01F).noSave().noSummon().fireImmune().clientTrackingRange(8).build("seat"));

    private ModEntities() {
    }
}
