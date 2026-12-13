package com.tacztycoon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.machine.MachineBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Moving parts of the Tycoon machines: the lathe's spinning chuck, the mill's travelling head and spindle,
 * the loader's ram and shell plate, the generator's flywheel. They move while the machine is working.
 */
public class MachineAnimRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    enum Kind { SPIN, SLIDE, PRESS, STEP }

    /** A separately baked model part and how it moves. Pivot in model pixels; axis 'x', 'y' or 'z'. */
    record Anim(String model, Kind kind, char axis, float px, float py, float pz, float amount, float period, Anim with) {
        Anim(String model, Kind kind, char axis, float px, float py, float pz, float amount, float period) {
            this(model, kind, axis, px, py, pz, amount, period, null);
        }
    }

    private static final Anim FAB_HEAD = new Anim("arms_fabricator_head", Kind.SLIDE, 'x', 0, 0, 0, 3.0F, 90);
    public static final Map<String, List<Anim>> ANIMS = Map.of(
            "rifling_lathe", List.of(new Anim("rifling_lathe_spindle", Kind.SPIN, 'x', 8, 11.5F, 8, 30, 0)),
            "arms_fabricator", List.of(FAB_HEAD, new Anim("arms_fabricator_bit", Kind.SPIN, 'y', 8, 0, 7, 40, 0, FAB_HEAD)),
            "cartridge_loader", List.of(new Anim("cartridge_loader_ram", Kind.PRESS, 'y', 0, 0, 0, -2.5F, 30),
                    new Anim("cartridge_loader_plate", Kind.STEP, 'y', 10, 0, 8, 90, 30)),
            "combustion_generator", List.of(new Anim("combustion_generator_flywheel", Kind.SPIN, 'x', 12, 7, 8, 18, 0)),
            "vehicle_bay", List.of(new Anim("vehicle_bay_hoist", Kind.SLIDE, 'x', 0, 0, 0, 3.5F, 120)));

    public MachineAnimRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    public static List<ResourceLocation> models() {
        List<ResourceLocation> out = new ArrayList<>();
        ANIMS.values().forEach(list -> list.forEach(a -> out.add(TaczTycoon.id("block/" + a.model()))));
        return out;
    }

    @Override
    public void render(T be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        List<Anim> anims = key == null ? null : ANIMS.get(key.getPath());
        if (anims == null || be.getLevel() == null) {
            return;
        }
        boolean on = state.hasProperty(MachineBlock.LIT) && state.getValue(MachineBlock.LIT);
        float time = on ? (be.getLevel().getGameTime() % 72000L) + partialTick : 0.0F;
        Direction facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
        var renderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        var models = Minecraft.getInstance().getModelManager();
        for (Anim anim : anims) {
            BakedModel model = models.getModel(TaczTycoon.id("block/" + anim.model()));
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + 180.0F));
            pose.translate(-0.5, 0, -0.5);
            if (anim.with() != null) {
                apply(pose, anim.with(), time);
            }
            apply(pose, anim, time);
            renderer.renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), state, model, 1.0F, 1.0F, 1.0F,
                    light, overlay, ModelData.EMPTY, RenderType.cutout());
            pose.popPose();
        }
    }

    private static void apply(PoseStack pose, Anim a, float time) {
        switch (a.kind()) {
            case SPIN -> rotate(pose, a, time * a.amount());
            case STEP -> {
                float phase = (time % a.period()) / a.period();
                float step = (float) Math.floor(time / a.period()) + smooth(Math.max(0, (phase - 0.6F) / 0.4F));
                rotate(pose, a, step * a.amount());
            }
            case SLIDE -> translate(pose, a.axis(), (float) Math.sin(time * 2 * Math.PI / a.period()) * a.amount() / 16.0F);
            case PRESS -> {
                float phase = (time % a.period()) / a.period();
                float down = phase < 0.25F ? smooth(phase / 0.25F) : 1.0F - smooth((phase - 0.25F) / 0.75F);
                translate(pose, a.axis(), down * a.amount() / 16.0F);
            }
        }
    }

    private static float smooth(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static void translate(PoseStack pose, char axis, float d) {
        pose.translate(axis == 'x' ? d : 0, axis == 'y' ? d : 0, axis == 'z' ? d : 0);
    }

    private static void rotate(PoseStack pose, Anim a, float degrees) {
        pose.translate(a.px() / 16.0, a.py() / 16.0, a.pz() / 16.0);
        pose.mulPose((a.axis() == 'x' ? Axis.XP : a.axis() == 'y' ? Axis.YP : Axis.ZP).rotationDegrees(degrees));
        pose.translate(-a.px() / 16.0, -a.py() / 16.0, -a.pz() / 16.0);
    }
}
