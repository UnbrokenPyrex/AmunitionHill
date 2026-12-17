package com.dusklegion.client;

import com.dusklegion.DuskLegion;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The shadow render types: any render type a creature asks for (its skin, armour, the gun in its hands) is swapped for one
 * drawn with the {@code dusklegion:shadow} shader on the same texture, which keeps only the texture's light and dark and
 * paints it in ash with a violet edge-light. Types that are not a textured model (text, glints, eyes) are left alone or
 * handled by the caller.
 */
public final class ShadowTypes extends RenderStateShard {
    /** What {@link #map} returns for a type that should be drawn unchanged but tinted (eyes, energy, anything untextured). */
    public static final RenderType KEEP = RenderType.solid();
    /** What {@link #map} returns for a type that should not be drawn on a shadow at all (enchantment glint). */
    public static final RenderType DROP = RenderType.translucent();
    /** What {@link #map} returns for a type that must not be touched at all (text). */
    public static final RenderType PLAIN = RenderType.cutout();

    @Nullable
    private static ShaderInstance shader;
    private static final Map<RenderType, RenderType> CACHE = new IdentityHashMap<>();
    private static final Map<ResourceLocation, RenderType> BY_TEXTURE = new HashMap<>();
    private static Field stateField;
    private static Field textureField;
    private static Method textureMethod;
    private static boolean reflectionBroken;

    private ShadowTypes() {
        super("dusklegion_shadow_types", () -> {
        }, () -> {
        });
    }

    public static void setShader(ShaderInstance s) {
        shader = s;
        CACHE.clear();
        BY_TEXTURE.clear();
        DuskLegion.LOGGER.info("Dusk Legion client: shadow shader loaded");
    }

    @Nullable
    static ShaderInstance shader() {
        return shader;
    }

    private static Object irisApi;
    private static Method irisPackInUse;
    private static boolean irisChecked;

    /**
     * Whether shadows can use their own shader: not when it failed to load, and not while an Oculus/Iris shader pack is on
     * (those draw entities through their own programs), where shadows fall back to plain tinting.
     */
    static boolean shaderUsable() {
        if (shader == null) {
            return false;
        }
        if (!irisChecked) {
            irisChecked = true;
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                irisApi = api.getMethod("getInstance").invoke(null);
                irisPackInUse = api.getMethod("isShaderPackInUse");
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
                irisApi = null;
            }
        }
        if (irisApi != null) {
            try {
                return !(Boolean) irisPackInUse.invoke(irisApi);
            } catch (ReflectiveOperationException | RuntimeException e) {
                irisApi = null;
            }
        }
        return true;
    }

    /** The shadow version of a render type, or KEEP / DROP / PLAIN. */
    public static RenderType map(RenderType type) {
        RenderType known = CACHE.get(type);
        if (known != null) {
            return known;
        }
        RenderType out = decide(type);
        CACHE.put(type, out);
        return out;
    }

    private static RenderType decide(RenderType type) {
        String name = nameOf(type);
        if (name.startsWith("text") || name.contains("lines") || name.contains("leash") || name.contains("lightning")) {
            return PLAIN;
        }
        if (name.contains("glint")) {
            return DROP;
        }
        if (shader == null || name.contains("eyes") || name.contains("energy") || name.contains("beam") || name.contains("outline")) {
            return KEEP;
        }
        Optional<ResourceLocation> tex = texture(type);
        if (tex.isEmpty()) {
            return KEEP;
        }
        return BY_TEXTURE.computeIfAbsent(tex.get(), ShadowTypes::create);
    }

    private static RenderType create(ResourceLocation texture) {
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(new ShaderStateShard(ShadowTypes::shader))
                .setTextureState(new TextureStateShard(texture, false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .createCompositeState(true);
        return RenderType.create("dusklegion_shadow", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, true, true, state);
    }

    static String nameOf(RenderType type) {
        String s = type.toString();
        int open = s.indexOf('[');
        int colon = s.indexOf(':', open + 1);
        if (s.startsWith("RenderType[") && colon > open) {
            return s.substring(open + 1, colon);
        }
        return s.length() > 48 ? s.substring(0, 48) : s;
    }

    /**
     * The texture a render type draws with. Render types keep it private, so it is found by type rather than by name (the
     * names differ between development and the game).
     */
    static Optional<ResourceLocation> texture(RenderType type) {
        if (reflectionBroken) {
            return Optional.empty();
        }
        try {
            if (stateField == null || !stateField.getDeclaringClass().isInstance(type)) {
                stateField = null;
                for (Class<?> c = type.getClass(); c != null && c != Object.class && stateField == null; c = c.getSuperclass()) {
                    for (Field f : c.getDeclaredFields()) {
                        if (f.getType() == RenderType.CompositeState.class) {
                            f.setAccessible(true);
                            stateField = f;
                            break;
                        }
                    }
                }
                if (stateField == null) {
                    return Optional.empty();
                }
            }
            Object state = stateField.get(type);
            if (state == null) {
                return Optional.empty();
            }
            if (textureField == null) {
                for (Field f : RenderType.CompositeState.class.getDeclaredFields()) {
                    if (EmptyTextureStateShard.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        textureField = f;
                        break;
                    }
                }
                for (Method m : EmptyTextureStateShard.class.getDeclaredMethods()) {
                    if (m.getParameterCount() == 0 && m.getReturnType() == Optional.class) {
                        m.setAccessible(true);
                        textureMethod = m;
                        break;
                    }
                }
                if (textureField == null || textureMethod == null) {
                    reflectionBroken = true;
                    DuskLegion.LOGGER.warn("Dusk Legion client: cannot read render type textures; shadows are tinted instead");
                    return Optional.empty();
                }
            }
            Object shard = textureField.get(state);
            if (shard == null) {
                return Optional.empty();
            }
            Object tex = textureMethod.invoke(shard);
            if (tex instanceof Optional<?> o && o.isPresent() && o.get() instanceof ResourceLocation rl) {
                return Optional.of(rl);
            }
            return Optional.empty();
        } catch (ReflectiveOperationException | RuntimeException e) {
            reflectionBroken = true;
            DuskLegion.LOGGER.warn("Dusk Legion client: cannot read render type textures ({}); shadows are tinted instead", e.toString());
            return Optional.empty();
        }
    }
}
