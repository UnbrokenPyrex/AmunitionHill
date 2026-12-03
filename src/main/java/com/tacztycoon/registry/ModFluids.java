package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Consumer;

/** Molten Chlorophyte, for the Tinkers' Construct smeltery and casting table. */
public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, TaczTycoon.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, TaczTycoon.MODID);

    private static final ResourceLocation STILL = TaczTycoon.id("block/molten_chlorophyte_still");
    private static final ResourceLocation FLOW = TaczTycoon.id("block/molten_chlorophyte_flow");

    public static final RegistryObject<FluidType> MOLTEN_CHLOROPHYTE_TYPE = FLUID_TYPES.register("molten_chlorophyte",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid.tacztycoon.molten_chlorophyte")
                    .density(3000).viscosity(6000).temperature(1000).lightLevel(9)
                    .canSwim(false).canDrown(false).canPushEntity(true)
                    .pathType(BlockPathTypes.LAVA).adjacentPathType(null)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA)) {
                @Override
                public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override
                        public ResourceLocation getStillTexture() {
                            return STILL;
                        }

                        @Override
                        public ResourceLocation getFlowingTexture() {
                            return FLOW;
                        }
                    });
                }
            });

    public static final RegistryObject<FlowingFluid> MOLTEN_CHLOROPHYTE = FLUIDS.register("molten_chlorophyte",
            () -> new ForgeFlowingFluid.Source(properties()));
    public static final RegistryObject<FlowingFluid> FLOWING_MOLTEN_CHLOROPHYTE = FLUIDS.register("flowing_molten_chlorophyte",
            () -> new ForgeFlowingFluid.Flowing(properties()));

    private ModFluids() {
    }

    private static ForgeFlowingFluid.Properties properties() {
        return new ForgeFlowingFluid.Properties(MOLTEN_CHLOROPHYTE_TYPE, MOLTEN_CHLOROPHYTE, FLOWING_MOLTEN_CHLOROPHYTE)
                .bucket(() -> ModItems.byName("molten_chlorophyte_bucket"))
                .block(ModBlocks.MOLTEN_CHLOROPHYTE)
                .slopeFindDistance(2).levelDecreasePerBlock(2).tickRate(30);
    }
}
