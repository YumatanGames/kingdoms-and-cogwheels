package ht.hearthlands.kcwmenu;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.loading.FMLPaths;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Puts the FancyMenu layout and its settings in place before any mod starts (that is why this is a mixin plugin).
 * This happens once per REVISION. Whatever the player changes in FancyMenu afterwards stays as it is.
 */
public final class Setup implements IMixinConfigPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("kcw_menu");
    private static final String REVISION = "1";
    private static final String[] LAYOUTS = {"kcw_title_screen.txt"};
    private static final String TITLE = "net.minecraft.client.gui.screens.TitleScreen";

    @Override
    public void onLoad(String mixinPackage) {
        try {
            install(FMLPaths.CONFIGDIR.get());
        } catch (IOException | RuntimeException e) {
            LOG.error("The menu files could not be written; the menus still get their wooden look", e);
        }
    }

    static void install(Path config) throws IOException {
        Path stamp = config.resolve("kcw_menu").resolve("installed.txt");
        if (Files.exists(stamp) && Files.readString(stamp).strip().equals(REVISION)) {
            return;
        }
        Path fancy = config.resolve("fancymenu");
        Path layouts = fancy.resolve("customization");
        Files.createDirectories(layouts);
        for (String name : LAYOUTS) {
            Path target = layouts.resolve(name);
            if (Files.exists(target)) {
                Files.copy(target, stamp.resolveSibling(name + ".old"), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.writeString(target, read("customization/" + name));
        }
        settings(fancy.resolve("options.txt"));
        screens(fancy.resolve("customizablemenus.txt"));
        Files.createDirectories(stamp.getParent());
        Files.writeString(stamp, REVISION);
        LOG.info("Menu files written, revision {}", REVISION);
    }

    /** FancyMenu only changes screens that are on this list, and it wants their full class names here. */
    private static void screens(Path file) throws IOException {
        List<String> lines = Files.exists(file) ? new ArrayList<>(Files.readAllLines(file)) : new ArrayList<>(List.of("type = customizablemenus", ""));
        if (lines.stream().noneMatch(line -> line.strip().startsWith(TITLE))) {
            lines.addAll(List.of(TITLE + " {", "}", ""));
            Files.write(file, lines);
        }
    }

    /** Sets our lines in FancyMenu's options and leaves all others alone. The file is made of "T:key = 'value';" under "##[group]". */
    private static void settings(Path file) throws IOException {
        Map<String, String> ours = new LinkedHashMap<>();
        String group = "";
        Map<String, String> groups = new LinkedHashMap<>();
        for (String line : read("options.txt").split("\\R")) {
            if (line.startsWith("##[")) {
                group = line;
            } else if (line.contains(" = ")) {
                ours.put(key(line), line);
                groups.put(key(line), group);
            }
        }
        List<String> out = new ArrayList<>();
        if (Files.exists(file)) {
            for (String line : Files.readAllLines(file)) {
                String mine = line.contains(" = ") ? ours.remove(key(line)) : null;
                out.add(mine == null ? line : mine);
            }
        }
        String last = "";
        for (Map.Entry<String, String> left : ours.entrySet()) {
            String wanted = groups.get(left.getKey());
            int at = out.indexOf(wanted);
            if (at >= 0) {
                out.add(at + 1, left.getValue());
            } else {
                if (!wanted.equals(last)) {
                    out.add("");
                    out.add(wanted);
                    out.add("");
                }
                out.add(left.getValue());
            }
            last = wanted;
        }
        Files.write(file, out);
    }

    private static String key(String line) {
        return line.substring(line.indexOf(':') + 1, line.indexOf(" = ")).strip();
    }

    private static String read(String name) throws IOException {
        try (InputStream in = Setup.class.getResourceAsStream("/fancymenu/" + name)) {
            if (in == null) {
                throw new IOException("missing in the jar: " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
