package com.tacztycoon.client.vehicle;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacztycoon.TaczTycoon;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.DataInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Loads the vehicles' meshes (assets/tacztycoon/vehicles/&lt;id&gt;/*.vmesh, written by tools/build_vehicles.py) and their
 * description JSON (wheels, track path, textures), and draws meshes into a vertex consumer.
 */
public final class VehicleModels implements ResourceManagerReloadListener {
    public static final VehicleModels INSTANCE = new VehicleModels();
    private static final Map<String, Model> CACHE = new HashMap<>();

    /** A mesh: per quad 4 x (x, y, z, u, v) and a normal. */
    public static final class Mesh {
        final float[] pos;
        final float[] uv;
        final float[] nrm;
        final int quads;

        Mesh(int quads) {
            this.quads = quads;
            this.pos = new float[quads * 12];
            this.uv = new float[quads * 8];
            this.nrm = new float[quads * 3];
        }

        public void draw(PoseStack.Pose pose, VertexConsumer vc, int light, int overlay, float r, float g, float b) {
            draw(pose, vc, light, overlay, r, g, b, false);
        }

        /** mirrored: the pose mirrors one axis, so the winding is reversed to keep faces outward. */
        public void draw(PoseStack.Pose pose, VertexConsumer vc, int light, int overlay, float r, float g, float b, boolean mirrored) {
            Matrix4f m = pose.pose();
            Matrix3f n = pose.normal();
            for (int q = 0; q < quads; q++) {
                float nx = nrm[q * 3], ny = nrm[q * 3 + 1], nz = nrm[q * 3 + 2];
                for (int kk = 0; kk < 4; kk++) {
                    int k = mirrored ? 3 - kk : kk;
                    int p = q * 12 + k * 3;
                    int t = q * 8 + k * 2;
                    vc.vertex(m, pos[p], pos[p + 1], pos[p + 2]).color(r, g, b, 1.0F).uv(uv[t], uv[t + 1])
                            .overlayCoords(overlay).uv2(light).normal(n, nx, ny, nz).endVertex();
                }
            }
        }
    }

    public record Wheel(String mesh, float x, float y, float z, float r, int side, boolean steer) {
    }

    public static final class Model {
        public final Map<String, Mesh> meshes = new HashMap<>();
        public final List<Wheel> wheels = new ArrayList<>();
        public ResourceLocation texture;
        public ResourceLocation zombieTexture;
        public float trackPitch;
        public float trackX;
        /** The closed track loop in (z, y), and the length along it. */
        public float[] trackZ;
        public float[] trackY;
        public float trackLength;
        /** +1 when the loop runs counter-clockwise in (z, y) (the ground run goes toward +z). */
        public int trackWinding = 1;

        public Mesh mesh(String name) {
            return meshes.get(name);
        }
    }

    private VehicleModels() {
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        CACHE.clear();
    }

    public static Model get(String id) {
        return CACHE.computeIfAbsent(id, VehicleModels::load);
    }

    private static Model load(String id) {
        Model model = new Model();
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        try {
            Optional<Resource> res = rm.getResource(TaczTycoon.id("vehicles/" + id + ".json"));
            if (res.isEmpty()) {
                TaczTycoon.LOGGER.error("TaCZ Tycoon: vehicle model {} is missing", id);
                return model;
            }
            JsonObject json;
            try (InputStream in = res.get().open()) {
                json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
            model.texture = new ResourceLocation(json.get("texture").getAsString());
            model.zombieTexture = new ResourceLocation(json.get("zombie_texture").getAsString());
            for (JsonElement e : json.getAsJsonArray("parts")) {
                String name = e.getAsJsonObject().get("name").getAsString();
                model.meshes.put(name, mesh(rm, id, name));
            }
            for (JsonElement e : json.getAsJsonArray("wheels")) {
                JsonObject w = e.getAsJsonObject();
                String mesh = w.get("mesh").getAsString();
                int side = w.get("side").getAsInt();
                if (!model.meshes.containsKey(mesh)) {
                    model.meshes.put(mesh, mesh(rm, id, mesh));
                }
                model.wheels.add(new Wheel(mesh, w.get("x").getAsFloat(), w.get("y").getAsFloat(), w.get("z").getAsFloat(),
                        w.get("r").getAsFloat(), side, w.get("steer").getAsBoolean()));
            }
            if (json.has("track") && json.get("track").isJsonObject()) {
                JsonObject t = json.getAsJsonObject("track");
                model.trackPitch = t.get("pitch").getAsFloat();
                model.trackX = t.get("x").getAsFloat();
                JsonArray path = t.getAsJsonArray("path");
                model.trackZ = new float[path.size()];
                model.trackY = new float[path.size()];
                float len = 0;
                for (int i = 0; i < path.size(); i++) {
                    JsonArray p = path.get(i).getAsJsonArray();
                    model.trackZ[i] = p.get(0).getAsFloat();
                    model.trackY[i] = p.get(1).getAsFloat();
                }
                for (int i = 0; i < path.size(); i++) {
                    int j = (i + 1) % path.size();
                    len += (float) Math.hypot(model.trackZ[j] - model.trackZ[i], model.trackY[j] - model.trackY[i]);
                }
                model.trackLength = len;
                float area = 0;
                for (int i = 0; i < path.size(); i++) {
                    int j = (i + 1) % path.size();
                    area += model.trackZ[i] * model.trackY[j] - model.trackZ[j] * model.trackY[i];
                }
                model.trackWinding = area >= 0 ? 1 : -1;
                model.meshes.put("link", mesh(rm, id, "link"));
            }
        } catch (Exception ex) {
            TaczTycoon.LOGGER.error("TaCZ Tycoon: could not load vehicle model {}", id, ex);
        }
        return model;
    }

    private static Mesh mesh(ResourceManager rm, String id, String name) throws java.io.IOException {
        Optional<Resource> res = rm.getResource(TaczTycoon.id("vehicles/" + id + "/" + name + ".vmesh"));
        if (res.isEmpty()) {
            TaczTycoon.LOGGER.error("TaCZ Tycoon: vehicle mesh {}/{} is missing", id, name);
            return new Mesh(0);
        }
        try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(res.get().open()))) {
            int n = in.readInt();
            Mesh m = new Mesh(n);
            for (int q = 0; q < n; q++) {
                for (int k = 0; k < 4; k++) {
                    m.pos[q * 12 + k * 3] = in.readFloat();
                    m.pos[q * 12 + k * 3 + 1] = in.readFloat();
                    m.pos[q * 12 + k * 3 + 2] = in.readFloat();
                    m.uv[q * 8 + k * 2] = in.readFloat();
                    m.uv[q * 8 + k * 2 + 1] = in.readFloat();
                }
                m.nrm[q * 3] = in.readFloat();
                m.nrm[q * 3 + 1] = in.readFloat();
                m.nrm[q * 3 + 2] = in.readFloat();
            }
            return m;
        }
    }
}
