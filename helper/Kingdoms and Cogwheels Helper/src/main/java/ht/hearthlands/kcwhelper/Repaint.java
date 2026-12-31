package ht.hearthlands.kcwhelper;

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
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.AddPackFindersEvent;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Gives some armor and people of other mods the colours of the pack. No picture of another mod is in here:
 * repaint.txt only says which colour becomes which, and the picture itself is read from the mod the player has.
 */
public final class Repaint implements PackResources {
    /** Loaded on clients only. */
    @Mod(value = KcwHelper.ID, dist = Dist.CLIENT)
    public static final class Client {
        public Client(IEventBus bus) {
            bus.addListener((AddPackFindersEvent event) -> {
                if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
                Map<ResourceLocation, Picture> pictures = read();
                PackLocationInfo info = new PackLocationInfo("kcw_helper_colours", Component.literal("Kingdoms & Cogwheels colours"), PackSource.BUILT_IN, Optional.empty());
                Pack pack = Pack.readMetaAndCreate(info, new Pack.ResourcesSupplier() {
                    @Override
                    public PackResources openPrimary(PackLocationInfo location) {
                        return new Repaint(location, pictures);
                    }

                    @Override
                    public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
                        return new Repaint(location, pictures);
                    }
                }, PackType.CLIENT_RESOURCES, new PackSelectionConfig(true, Pack.Position.TOP, true));
                if (pack != null) event.addRepositorySource(consumer -> consumer.accept(pack.hidden()));
                KcwHelper.LOG.info("{} pictures get the pack's colours", pack == null ? "No" : pictures.size());
            });
        }
    }

    private record Picture(Path source, Map<Integer, Integer> colours) {
        InputStream paint() throws IOException {
            try (InputStream in = Files.newInputStream(source); NativeImage image = NativeImage.read(in)) {
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int was = swap(image.getPixelRGBA(x, y));
                        Integer now = colours.get(was >>> 24 == 0 ? 0 : was);
                        if (now != null) image.setPixelRGBA(x, y, swap(now));
                    }
                }
                return new ByteArrayInputStream(image.asByteArray());
            }
        }
    }

    private final PackLocationInfo location;
    private final Map<ResourceLocation, Picture> pictures;

    private Repaint(PackLocationInfo location, Map<ResourceLocation, Picture> pictures) {
        this.location = location;
        this.pictures = pictures;
    }

    /** Pictures of mods that are not there are left out. */
    private static Map<ResourceLocation, Picture> read() {
        List<Map<Integer, Integer>> tables = new ArrayList<>();
        Map<ResourceLocation, Picture> pictures = new HashMap<>();
        try (InputStream in = Repaint.class.getResourceAsStream("/repaint.txt");
             BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = lines.readLine()) != null; ) {
                String[] s = line.trim().split(" ");
                if (s[0].equals("T")) {
                    Map<Integer, Integer> table = new HashMap<>();
                    for (int i = 2; i < s.length; i++) {
                        int cut = s[i].indexOf('>');
                        table.put(Integer.parseUnsignedInt(s[i].substring(0, cut), 16), Integer.parseUnsignedInt(s[i].substring(cut + 1), 16));
                    }
                    tables.add(table);
                } else if (s[0].equals("P")) {
                    var mod = ModList.get().getModFileById(s[2]);
                    if (mod == null) continue;
                    Path source = mod.getFile().findResource(s[3].split("/"));
                    if (!Files.exists(source)) continue;
                    String[] to = s[1].split("/", 3);
                    pictures.put(ResourceLocation.fromNamespaceAndPath(to[1], to[2]), new Picture(source, tables.get(Integer.parseInt(s[4]))));
                }
            }
        } catch (IOException | RuntimeException e) {
            KcwHelper.LOG.error("The pack's colours could not be read", e);
        }
        return pictures;
    }

    /** The game keeps blue and red the other way round. */
    private static int swap(int c) {
        return c & 0xFF00FF00 | (c & 0xFF) << 16 | (c >> 16) & 0xFF;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
        Picture picture = type == PackType.CLIENT_RESOURCES ? pictures.get(id) : null;
        return picture == null ? null : picture::paint;
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        if (type != PackType.CLIENT_RESOURCES) return;
        pictures.forEach((id, picture) -> {
            if (id.getNamespace().equals(namespace) && id.getPath().startsWith(path + "/")) output.accept(id, picture::paint);
        });
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? pictures.keySet().stream().map(ResourceLocation::getNamespace).collect(Collectors.toSet()) : Set.of();
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... elements) {
        return null;
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T getMetadataSection(MetadataSectionSerializer<T> serializer) {
        return serializer == PackMetadataSection.TYPE ? (T) new PackMetadataSection(Component.literal("Colours of the pack"), SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES)) : null;
    }

    @Override
    public PackLocationInfo location() {
        return location;
    }

    @Override
    public void close() {
    }
}
