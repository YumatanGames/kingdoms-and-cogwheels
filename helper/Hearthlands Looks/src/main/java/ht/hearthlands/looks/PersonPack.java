package ht.hearthlands.looks;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client side: a resource pack without files. When the game asks for the picture of a person, it
 * is painted from the parts that its name lists. Everything that shows villagers (the world, the
 * family tree, other mods) just sees a normal picture.
 */
public final class PersonPack implements PackResources {
    /** Loaded on clients only. */
    @Mod(value = HearthlandsLooks.MOD_ID, dist = Dist.CLIENT)
    public static final class Client {
        public Client(IEventBus bus) {
            if (HearthlandsLooks.REBORN) NeoForge.EVENT_BUS.addListener(NamePlate::onNameTag);
            bus.addListener((AddPackFindersEvent event) -> {
                if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
                PackLocationInfo info = new PackLocationInfo("hearthlands_looks_people", Component.literal("Hearthlands Looks"), PackSource.BUILT_IN, Optional.empty());
                Pack pack = Pack.readMetaAndCreate(info, new Pack.ResourcesSupplier() {
                    @Override
                    public PackResources openPrimary(PackLocationInfo location) {
                        return new PersonPack(location);
                    }

                    @Override
                    public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
                        return new PersonPack(location);
                    }
                }, PackType.CLIENT_RESOURCES, new PackSelectionConfig(true, Pack.Position.BOTTOM, true));
                if (pack != null) event.addRepositorySource(consumer -> consumer.accept(pack.hidden()));
                else HearthlandsLooks.LOG.error("The pack with the villager pictures could not be made");
            });
        }
    }

    private static final int[] EMPTY = new int[0];
    private static final Map<String, int[]> PARTS = new ConcurrentHashMap<>();
    private final PackLocationInfo location;

    private PersonPack(PackLocationInfo location) {
        this.location = location;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
        if (type != PackType.CLIENT_RESOURCES || !id.getNamespace().equals(HearthlandsLooks.MOD_ID) || !id.getPath().startsWith("person/")) return null;
        String path = id.getPath();
        return Genes.read(path) == null ? null : () -> new ByteArrayInputStream(paint(path));
    }

    /** The name was checked before, so every part exists. */
    private static byte[] paint(String path) throws IOException {
        String[] s = path.substring("person/".length(), path.length() - ".png".length()).split("\\.");
        boolean man = s[0].equals("m"), kid = s[1].equals("k");
        String clothes = Parts.clothes(man, kid) + "/" + s[2];
        int[] pixels = Painter.paint(part((man ? "face_m/" : "face_f/") + s[5]), part(clothes), part(clothes + ".skin"), part(clothes + ".hat"), part((man ? "hair_m/" : "hair_f/") + s[3]),
                s[4].equals(Genes.NONE) ? null : part("beard/" + s[4]), Integer.parseInt(s[6]), Parts.SKIN[Integer.parseInt(s[7])], Parts.HAIR.get(s[8]), Parts.EYES.get(s[9]));
        try (NativeImage image = new NativeImage(Painter.SIZE, Painter.SIZE, true)) {
            for (int i = 0; i < pixels.length; i++) image.setPixelRGBA(i % Painter.SIZE, i / Painter.SIZE, swap(pixels[i]));
            return image.asByteArray();
        }
    }

    private static int[] part(String name) {
        int[] part = PARTS.computeIfAbsent(name, n -> {
            try (InputStream in = PersonPack.class.getResourceAsStream(Parts.FOLDER + n + ".png")) {
                if (in == null) return EMPTY;
                try (NativeImage image = NativeImage.read(in)) {
                    int[] out = new int[Painter.SIZE * Painter.SIZE];
                    for (int i = 0; i < out.length; i++) out[i] = swap(image.getPixelRGBA(i % Painter.SIZE, i / Painter.SIZE));
                    return out;
                }
            } catch (IOException e) {
                HearthlandsLooks.LOG.error("Could not read the villager part {}", n, e);
                return EMPTY;
            }
        });
        return part.length == 0 ? null : part;
    }

    /** The game keeps blue and red the other way round. */
    private static int swap(int c) {
        return c & 0xFF00FF00 | (c & 0xFF) << 16 | (c >> 16) & 0xFF;
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... elements) {
        return null;
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? Set.of(HearthlandsLooks.MOD_ID) : Set.of();
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T getMetadataSection(MetadataSectionSerializer<T> serializer) {
        return serializer == PackMetadataSection.TYPE ? (T) new PackMetadataSection(Component.literal("Villagers from parts"), SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES)) : null;
    }

    @Override
    public PackLocationInfo location() {
        return location;
    }

    @Override
    public void close() {
    }
}
