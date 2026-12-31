package ht.hearthlands.rugs.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import ht.hearthlands.rugs.HearthlandsRugs;
import ht.hearthlands.rugs.RugSizeRecipe;
import ht.hearthlands.rugs.shape.RugShape;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Markings;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The finished rug of one animal, ready to draw. Built once from the animal's own model and pictures, then kept. */
public final class RugMesh {
    /** Quads of one picture; eight numbers per corner: x y z u v and the normal. One unit is a block, the floor is at y = 0. */
    private record Sheet(ResourceLocation picture, int colour, float[] corners) {
    }

    private static final Map<CompoundTag, RugMesh> KEPT = new HashMap<>();
    private static final Map<ResourceLocation, ResourceLocation> PICTURES = new HashMap<>();
    private static final float[] NO_TURN = new float[3];
    private static final RugMesh NOTHING = new RugMesh(List.of(), List.of("no design"), new float[6]);

    private final List<Sheet> sheets;
    private final List<String> problems;
    private final float[] box;

    private RugMesh(List<Sheet> sheets, List<String> problems, float[] box) {
        this.sheets = sheets;
        this.problems = problems;
        this.box = box;
    }

    /** What went wrong while building it; empty if all is well. For the tests. */
    public List<String> problems() {
        return problems;
    }

    /** x0 y0 z0 x1 y1 z1 in blocks. */
    public float[] box() {
        return box;
    }

    public static void forget() {
        KEPT.clear();
        PICTURES.values().forEach(picture -> {
            if (picture.getNamespace().equals(HearthlandsRugs.ID)) {
                Minecraft.getInstance().getTextureManager().release(picture);
            }
        });
        PICTURES.clear();
    }

    public static RugMesh of(CompoundTag animal, Level level) {
        RugMesh mesh = KEPT.get(animal);
        if (mesh == null) {
            try {
                mesh = build(animal, level);
            } catch (Exception | LinkageError e) {
                LogUtils.getLogger().warn("No rug for {}", animal, e);
                mesh = new RugMesh(List.of(), List.of(e.toString()), new float[6]);
            }
            if (KEPT.size() > 500) {
                KEPT.clear();
            }
            KEPT.put(animal.copy(), mesh);
        }
        return mesh;
    }

    /** The light at a spot of the rug, in blocks from its middle. */
    public interface Light {
        int at(float x, float z);
    }

    public void draw(PoseStack pose, MultiBufferSource buffers, Light light, int overlay) {
        PoseStack.Pose at = pose.last();
        for (Sheet sheet : sheets) {
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(sheet.picture()));
            float[] c = sheet.corners();
            for (int i = 0; i < c.length; i += 8) {
                out.addVertex(at, c[i], c[i + 1], c[i + 2]).setColor(sheet.colour()).setUv(c[i + 3], c[i + 4]).setOverlay(overlay).setLight(light.at(c[i], c[i + 2]))
                        .setNormal(at, c[i + 5], c[i + 6], c[i + 7]);
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static RugMesh build(CompoundTag animal, Level level) throws ReflectiveOperationException {
        Entity entity = EntityType.create(animal, level).orElse(null);
        if (entity == null) {
            return NOTHING;
        }
        EntityRenderer renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        ResourceLocation picture = renderer.getTextureLocation(entity);
        RugDesigns.Design design = RugDesigns.find(animal, picture.getPath());
        if (design == null) {
            return NOTHING;
        }
        List<String> problems = new ArrayList<>();
        List<RugShape.Face> faces = new ArrayList<>();
        List<ResourceLocation> pictures = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        for (int i = 0; i < design.models().size(); i++) {
            ResourceLocation from = picture;
            int colour = -1;
            switch (design.pictures().get(i)) {
                case "auto" -> {
                }
                case "markings" -> from = entity instanceof Horse horse ? markings(horse.getMarkings()) : null;
                case "wool" -> {
                    from = ResourceLocation.withDefaultNamespace("textures/entity/sheep/sheep_fur.png");
                    colour = entity instanceof Sheep sheep ? Sheep.getColor(sheep.getColor()) : -1;
                }
                default -> from = ResourceLocation.parse(design.pictures().get(i));
            }
            pictures.add(from == null ? null : original(from));
            colours.add(colour);
            if (from != null) {
                ModelPart root = design.models().get(i).equals("live") ? liveRoot(renderer) : root(design.models().get(i));
                collect(root, "r", new Matrix4f(), 0, design, faces, i, "");
            }
        }
        List<RugShape.Face> rug = RugShape.build(faces, design.shape(), RugSizeRecipe.size(animal), problems);
        List<Sheet> sheets = new ArrayList<>();
        for (int i = 0; i < pictures.size(); i++) {
            if (pictures.get(i) != null) {
                sheets.add(new Sheet(pictures.get(i), colours.get(i), corners(rug, i)));
            }
        }
        float[] b = RugShape.box(rug);
        return new RugMesh(sheets, problems, new float[]{-b[3] / 16, (24 - b[4]) / 16, b[2] / 16, -b[0] / 16, (24 - b[1]) / 16, b[5] / 16});
    }

    private static ResourceLocation markings(Markings markings) {
        String name = switch (markings) {
            case WHITE -> "white";
            case WHITE_FIELD -> "whitefield";
            case WHITE_DOTS -> "whitedots";
            case BLACK_DOTS -> "blackdots";
            default -> null;
        };
        return name == null ? null : ResourceLocation.withDefaultNamespace("textures/entity/horse/horse_markings_" + name + ".png");
    }

    /**
     * The picture as Minecraft or the mod painted it. Resource packs like Fresh Animations repaint animals for their own body
     * shapes, and those pictures do not fit the original model a rug is cut from.
     */
    private static ResourceLocation original(ResourceLocation picture) {
        return PICTURES.computeIfAbsent(picture, location -> {
            Minecraft minecraft = Minecraft.getInstance();
            List<Resource> stack = minecraft.getResourceManager().getResourceStack(location);
            if (stack.size() < 2) {
                return location;
            }
            try (InputStream in = stack.getFirst().open()) {
                ResourceLocation own = HearthlandsRugs.id("original/" + location.getNamespace() + "/" + location.getPath());
                minecraft.getTextureManager().register(own, new DynamicTexture(NativeImage.read(in)));
                return own;
            } catch (java.io.IOException e) {
                return location;
            }
        });
    }

    private static ModelPart root(String name) {
        String[] layer = name.split("#");
        LayerDefinition definition = Minecraft.getInstance().getEntityModels().roots.get(new ModelLayerLocation(ResourceLocation.parse(layer[0]), layer[1]));
        if (definition == null) {
            throw new IllegalArgumentException("there is no model " + name);
        }
        return definition.bakeRoot(); // straight from the definition, so animation packs cannot swap the parts
    }

    /** The model an animal is drawn with: the part that holds all the others. */
    private static ModelPart liveRoot(EntityRenderer<?> renderer) throws ReflectiveOperationException {
        EntityModel<?> model = ((LivingEntityRenderer<?, ?>) renderer).getModel();
        if (model instanceof HierarchicalModel<?> tree) {
            return tree.root();
        }
        ModelPart best = null;
        long most = -1;
        for (Class<?> type = model.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (field.getType() == ModelPart.class && !java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    ModelPart part = (ModelPart) field.get(model);
                    long parts = part == null ? -1 : part.getAllParts().count();
                    if (parts > most) {
                        best = part;
                        most = parts;
                    }
                }
            }
        }
        if (best == null) {
            throw new IllegalArgumentException("no parts in " + model.getClass());
        }
        return best;
    }

    private static void collect(ModelPart part, String name, Matrix4f above, float lean, RugDesigns.Design design, List<RugShape.Face> out, int layer, String path) {
        if (design.hidden().contains(name)) {
            return;
        }
        float[] turn = design.poses().getOrDefault(name, NO_TURN);
        PartPose rest = part.getInitialPose(); // not the pose of the moment
        Matrix4f here = new Matrix4f(above).translate(rest.x, rest.y, rest.z)
                .rotateZ(rest.zRot + turn[2] * Mth.DEG_TO_RAD).rotateY(rest.yRot + turn[1] * Mth.DEG_TO_RAD).rotateX(rest.xRot + turn[0] * Mth.DEG_TO_RAD);
        float tilt = lean + turn[0] + (float) Math.toDegrees(rest.xRot);
        String full = path + "/" + name;
        int number = 0;
        for (ModelPart.Cube cube : part.cubes) {
            for (ModelPart.Polygon polygon : cube.polygons) {
                float[][] corners = new float[polygon.vertices.length][];
                for (int i = 0; i < corners.length; i++) {
                    ModelPart.Vertex vertex = polygon.vertices[i];
                    Vector3f p = here.transformPosition(new Vector3f(vertex.pos));
                    corners[i] = new float[]{p.x, p.y, p.z, vertex.u, vertex.v};
                }
                out.add(new RugShape.Face(corners, full + "#" + number, tilt, layer));
            }
            number++;
        }
        for (Map.Entry<String, ModelPart> child : part.children.entrySet()) {
            collect(child.getValue(), child.getKey(), here, tilt, design, out, layer, full);
        }
    }

    /** Cuts the faces of one picture into quads in blocks. Like every mob the model is turned over: x and y change sign. */
    private static float[] corners(List<RugShape.Face> rug, int layer) {
        List<float[]> quads = new ArrayList<>();
        for (RugShape.Face face : rug) {
            if (face.layer() != layer) {
                continue;
            }
            float[][] v = face.v();
            Vector3f normal = normal(v);
            if (normal == null) {
                continue;
            }
            for (int i = 1; i + 1 < v.length; i += 2) {
                float[] quad = new float[32];
                int[] order = {0, i, i + 1, Math.min(i + 2, v.length - 1)};
                for (int k = 0; k < 4; k++) {
                    float[] p = v[order[k]];
                    int at = k * 8;
                    quad[at] = -p[0] / 16;
                    quad[at + 1] = (24 - p[1]) / 16 + layer * 0.0005f;
                    quad[at + 2] = p[2] / 16;
                    quad[at + 3] = p[3];
                    quad[at + 4] = p[4];
                    quad[at + 5] = normal.x;
                    quad[at + 6] = normal.y;
                    quad[at + 7] = normal.z;
                }
                quads.add(quad);
            }
        }
        float[] all = new float[quads.size() * 32];
        for (int i = 0; i < quads.size(); i++) {
            System.arraycopy(quads.get(i), 0, all, i * 32, 32);
        }
        return all;
    }

    /** Points up or, for the sides, away from the middle; null for a face pressed to a line. */
    private static Vector3f normal(float[][] v) {
        Vector3f a = new Vector3f(-(v[1][0] - v[0][0]), -(v[1][1] - v[0][1]), v[1][2] - v[0][2]);
        Vector3f b = new Vector3f(-(v[2][0] - v[0][0]), -(v[2][1] - v[0][1]), v[2][2] - v[0][2]);
        Vector3f n = a.cross(b);
        if (n.lengthSquared() < 1e-8f) {
            return null;
        }
        n.normalize();
        if (n.y < -0.2f || Math.abs(n.y) <= 0.2f && n.x * -v[0][0] + n.z * v[0][2] < 0) {
            n.negate();
        }
        return n;
    }
}
