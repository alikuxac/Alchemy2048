package com.alikuxac.alchemy2048.client;

import com.alikuxac.alchemy2048.block.entity.AlchemyMatrixBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class AlchemyMatrixRenderer implements BlockEntityRenderer<AlchemyMatrixBlockEntity> {
    private final ItemRenderer itemRenderer;
    private final PoseStack itemPose = new PoseStack();
    private final Quaternionf rotation = new Quaternionf();
    private final Map<AlchemyMatrixBlockEntity, Display> displays = new WeakHashMap<>();

    public AlchemyMatrixRenderer(BlockEntityRendererProvider.Context context) {
        itemRenderer = context.getItemRenderer();
        AlchemyMatrixBlockEntity.CLIENT_TICK = this::prepareDisplay;
    }

    private void prepareDisplay(AlchemyMatrixBlockEntity blockEntity) {
        ItemStack stack = blockEntity.getDisplayStack();
        if (stack.isEmpty()) {
            displays.remove(blockEntity);
            return;
        }
        BakedModel model = itemRenderer.getModel(stack, blockEntity.getLevel(), null, 0);
        Display previous = displays.get(blockEntity);
        if (previous != null && previous.stack == stack && previous.model == model && !model.isCustomRenderer()) return;

        Map<RenderType, RecordingBuffer> recordings = new LinkedHashMap<>();
        itemRenderer.render(stack, ItemDisplayContext.FIXED, false, new PoseStack(),
                type -> recordings.computeIfAbsent(type, ignored -> new RecordingBuffer()),
                0, OverlayTexture.NO_OVERLAY, model);
        Mesh[] meshes = new Mesh[recordings.size()];
        int index = 0;
        for (Map.Entry<RenderType, RecordingBuffer> entry : recordings.entrySet()) {
            RecordingBuffer recording = entry.getValue();
            meshes[index++] = new Mesh(entry.getKey(), Arrays.copyOf(recording.vertices, recording.count * 8),
                    Arrays.copyOf(recording.attributes, recording.count * 3));
        }
        displays.put(blockEntity, new Display(stack, model, meshes));
    }

    @Override
    public void render(AlchemyMatrixBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Display display = displays.get(blockEntity);
        if (display == null || blockEntity.getDisplayStack().isEmpty() || blockEntity.getLevel() == null) return;

        float phase = ((blockEntity.getLevel().getGameTime() % 240L) + partialTick) * Mth.TWO_PI / 240.0f;
        itemPose.last().pose().set(poseStack.last().pose());
        itemPose.last().normal().set(poseStack.last().normal());
        itemPose.translate(0.5, 1.125 + Mth.sin(phase * 3.0f) * 0.025, 0.5);
        itemPose.mulPose(rotation.rotationY(phase));
        itemPose.scale(0.35f, 0.35f, 0.35f);
        Matrix4f pose = itemPose.last().pose();
        Matrix3f normal = itemPose.last().normal();
        for (Mesh mesh : display.meshes) {
            VertexConsumer buffer = buffers.getBuffer(mesh.type);
            float[] vertices = mesh.vertices;
            int[] attributes = mesh.attributes;
            for (int vertex = 0; vertex < attributes.length / 3; vertex++) {
                int v = vertex * 8;
                int a = vertex * 3;
                float x = vertices[v];
                float y = vertices[v + 1];
                float z = vertices[v + 2];
                float nx = vertices[v + 5];
                float ny = vertices[v + 6];
                float nz = vertices[v + 7];
                buffer.addVertex(pose.m00() * x + pose.m10() * y + pose.m20() * z + pose.m30(),
                                pose.m01() * x + pose.m11() * y + pose.m21() * z + pose.m31(),
                                pose.m02() * x + pose.m12() * y + pose.m22() * z + pose.m32())
                        .setColor(attributes[a])
                        .setUv(vertices[v + 3], vertices[v + 4])
                        .setOverlay(attributes[a + 1] == OverlayTexture.NO_OVERLAY ? packedOverlay : attributes[a + 1])
                        .setLight(attributes[a + 2] == 0 ? packedLight : attributes[a + 2])
                        .setNormal(normal.m00() * nx + normal.m10() * ny + normal.m20() * nz,
                                normal.m01() * nx + normal.m11() * ny + normal.m21() * nz,
                                normal.m02() * nx + normal.m12() * ny + normal.m22() * nz);
            }
        }
    }

    private record Display(ItemStack stack, BakedModel model, Mesh[] meshes) {}

    private record Mesh(RenderType type, float[] vertices, int[] attributes) {}

    private static final class RecordingBuffer implements VertexConsumer {
        private float[] vertices = new float[256];
        private int[] attributes = new int[96];
        private int count;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (count * 8 == vertices.length) {
                vertices = Arrays.copyOf(vertices, vertices.length * 2);
                attributes = Arrays.copyOf(attributes, attributes.length * 2);
            }
            int v = count * 8;
            vertices[v] = x;
            vertices[v + 1] = y;
            vertices[v + 2] = z;
            attributes[count * 3] = -1;
            attributes[count * 3 + 1] = OverlayTexture.NO_OVERLAY;
            count++;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            attributes[(count - 1) * 3] = alpha << 24 | red << 16 | green << 8 | blue;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            vertices[(count - 1) * 8 + 3] = u;
            vertices[(count - 1) * 8 + 4] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            attributes[(count - 1) * 3 + 1] = u | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            attributes[(count - 1) * 3 + 2] = u | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            vertices[(count - 1) * 8 + 5] = x;
            vertices[(count - 1) * 8 + 6] = y;
            vertices[(count - 1) * 8 + 7] = z;
            return this;
        }
    }
}
