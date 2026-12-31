package ht.hearthlands.looks;

import com.javic.slimpatch.entity.FamilyVillager;
import com.javic.slimpatch.familytree.FamilyTreeTracker;
import io.github.overlordsiii.villagernames.VillagerNames;
import io.github.overlordsiii.villagernames.api.RaiderNameManager;
import io.github.overlordsiii.villagernames.api.VillagerNameManager;
import io.github.overlordsiii.villagernames.config.VillagerGeneralConfig;
import io.github.overlordsiii.villagernames.util.VillagerUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.raid.Raider;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * The only class that touches Villager Names; use it through {@link Names}. The name itself is
 * "Ana Silva". The job is only added on the name plate, so the family tree and graves stay clean.
 */
final class NameBook {
    private static final String NAMED = "hearthlands_named";
    private static final String FAMILY = "hearthlands_family";

    private record Split(String first, String last) {
    }

    static boolean ready() {
        return VillagerNames.CONFIG != null;
    }

    private static VillagerGeneralConfig config() {
        return VillagerNames.CONFIG.villagerGeneralConfig;
    }

    static boolean illagers() {
        return config().illagerEntityNames;
    }

    static boolean onlyWhenLookedAt() {
        return config().nameTagNames;
    }

    static String first(boolean man) {
        return FirstNames.pick(VillagerNames.CONFIG.villagerNamesConfig.getNameList(), man);
    }

    static Boolean man(Villager villager) {
        return FirstNames.man(VillagerNameManager.getFirstName(villager));
    }

    // ---- villagers -----------------------------------------------------------------------

    static boolean unsettled(Entity e) {
        if (People.isVillager(e)) {
            Villager v = (Villager) e;
            return !v.getPersistentData().getBoolean(NAMED) || VillagerNameManager.getFirstName(v) == null || !raw(v).equals(VillagerNameManager.getFullName(v));
        }
        return (People.isTrader(e) || People.isAnyIllager(e)) && !e.getPersistentData().getBoolean(NAMED);
    }

    /** Villagers Reborn brings cured villagers back with their name as code: {"text":"Ana Silva"}. */
    static boolean garbled(Villager v) {
        return code(raw(v)) || code(v.getPersistentData().getString("SavedName"));
    }

    private static boolean code(String name) {
        return name.length() > 1 && (name.startsWith("{") && name.endsWith("}") || name.startsWith("\"") && name.endsWith("\""));
    }

    static void repair(ServerLevel level, Villager v) {
        CompoundTag data = v.getPersistentData();
        String saved = data.getString("SavedName");
        if (code(saved)) data.putString("SavedName", readable(v, saved));
        if (code(raw(v))) v.setCustomName(Component.literal(shown(v)));
        settle(level, v);
    }

    private static String readable(Entity e, String name) {
        if (!code(name)) return name;
        try {
            Component c = Component.Serializer.fromJson(name, e.registryAccess());
            return c == null ? name : c.getString().trim();
        } catch (RuntimeException notCode) {
            return name;
        }
    }

    static void settle(ServerLevel level, Entity e) {
        if (!unsettled(e)) return;
        if (e instanceof WanderingTrader t) trader(t);
        else if (e instanceof Raider r) illager(r);
        else villager(level, (Villager) e);
        e.getPersistentData().putBoolean(NAMED, true);
    }

    private static void villager(ServerLevel level, Villager v) {
        CompoundTag data = v.getPersistentData();
        String first = VillagerNameManager.getFirstName(v), last = VillagerNameManager.getLastName(v), own = VillagerNameManager.getPlayerName(v);
        boolean known = first != null && data.getBoolean(NAMED);
        // From the time as a normal villager: "Ana Silva the Farmer", or "Ana Silva" as if a player had chosen it.
        if (own != null && first != null && own.equals(full(first, last))) VillagerNameManager.setPlayerName(v, own = null);
        String shown = shown(v), plain = withoutJob(shown);
        if (known && own == null && !shown.isEmpty() && !plain.equals(full(first, last))) own = shown; // renamed in the mod's own window
        boolean typed = own != null || first == null && v instanceof FamilyVillager f && f.isBornFromFamilySystem();

        if (first == null) {
            Split s = own != null ? split(own) : plain.isEmpty() ? new Split(first(People.man(v)), null) : split(plain);
            first = s.first == null ? "Villager" : s.first;
            if (last == null) last = s.last;
        }
        // The names from before this mod did not know who is a man and who is a woman.
        Boolean man = FirstNames.man(first);
        if (!known && !typed && !data.getBoolean("slimpatch_restored") && man != null && man != People.man(v)) {
            String better = first(People.man(v));
            if (better != null) first = better;
        }
        String note = data.getString(FAMILY);
        data.remove(FAMILY);
        if (!note.isEmpty()) last = note;
        if (last == null) last = parentsFamily(level, v);
        if (last == null) last = VillagerUtil.generateRandomSurname();

        VillagerNameManager.setFirstName(v, first);
        VillagerNameManager.setLastName(v, last);
        VillagerNameManager.setProfessionName(null, v);
        if (own != null) VillagerNameManager.setPlayerName(v, own);
        if (own != null && own.equals(raw(v))) return;
        v.setCustomName(VillagerNameManager.getFullNameAsText(v, true));
        if (!data.getString("SavedName").isEmpty()) data.putString("SavedName", VillagerNameManager.getFullName(v));
        FamilyTreeTracker.onVillagerNameChanged(level.getServer(), v);
    }

    private static String raw(Entity e) {
        return e.getCustomName() == null ? "" : e.getCustomName().getString();
    }

    private static String shown(Entity e) {
        return readable(e, raw(e).trim());
    }

    private static String full(String first, String last) {
        if (last == null || !config().surNames) return first;
        return config().reverseLastNames ? last + " " + first : first + " " + last;
    }

    private static String withoutJob(String name) {
        int the = name.lastIndexOf(" the ");
        return the > 0 ? name.substring(0, the) : name;
    }

    /** Family names can have more than one word: "Ana Del Rosario". */
    private static Split split(String name) {
        String[] w = name.trim().split("\\s+");
        if (w.length < 2) return new Split(w[0].isEmpty() ? null : w[0], null);
        if (config().reverseLastNames) return new Split(w[w.length - 1], String.join(" ", List.of(w).subList(0, w.length - 1)));
        List<String> families = VillagerNames.CONFIG.sureNamesConfig.getNameList();
        for (int i = 1; i < w.length; i++) {
            String rest = String.join(" ", List.of(w).subList(i, w.length));
            if (i == w.length - 1 || families.contains(rest)) return new Split(String.join(" ", List.of(w).subList(0, i)), rest);
        }
        throw new IllegalStateException(name);
    }

    // ---- families ------------------------------------------------------------------------

    static void onBirth(Villager one, Villager two, Villager child) {
        String family = family(List.of(one, two));
        if (family != null) child.getPersistentData().putString(FAMILY, family);
    }

    /** The father's family name, so brothers and sisters always share one. */
    private static String family(List<Villager> parents) {
        return parents.stream().filter(p -> VillagerNameManager.getLastName(p) != null)
                .min(Comparator.comparing((Villager p) -> !People.man(p)).thenComparing(Entity::getUUID)).map(VillagerNameManager::getLastName).orElse(null);
    }

    private static String parentsFamily(ServerLevel level, Villager child) {
        List<Villager> here = new ArrayList<>();
        for (UUID id : People.parents(child)) if (level.getEntity(id) instanceof Villager p) here.add(p);
        String family = family(here);
        if (family != null || !(child instanceof FamilyVillager f)) return family;
        for (String name : new String[]{f.getParentVillagerName(), f.getParentVillager2Name()}) if (name != null && !name.isBlank()) {
            Split s = split(withoutJob(name));
            if (s.last != null) return s.last;
        }
        return null;
    }

    // ---- from a normal villager to one of Villagers Reborn -------------------------------

    static void keep(Villager v, CompoundTag kept) {
        put(kept, "first", VillagerNameManager.getFirstName(v));
        put(kept, "last", VillagerNameManager.getLastName(v));
        put(kept, "own", VillagerNameManager.getPlayerName(v));
    }

    private static void put(CompoundTag kept, String key, String name) {
        if (name != null) kept.putString(key, name);
    }

    static void giveBack(CompoundTag kept, Villager v) {
        if (kept.contains("first")) {
            VillagerNameManager.setFirstName(v, kept.getString("first"));
            if (kept.contains("last")) VillagerNameManager.setLastName(v, kept.getString("last"));
        }
        if (kept.contains("own")) VillagerNameManager.setPlayerName(v, kept.getString("own"));
    }

    // ---- traders and illagers ------------------------------------------------------------

    /** The other mod only calls them Wanderer and Traveler. */
    private static void trader(WanderingTrader t) {
        if (!config().wanderingTraderNames) return;
        String shown = shown(t), ending = " the " + config().wanderingTraderText;
        boolean nameless = shown.isEmpty() || shown.equals("Wanderer") || shown.equals("Traveler");
        if (!nameless && !shown.endsWith(ending)) return;
        boolean man = !People.woman(t);
        Split s = nameless ? new Split(null, null) : split(withoutJob(shown));
        Boolean fits = FirstNames.man(s.first);
        String first = s.first == null || fits != null && fits != man ? first(man) : s.first;
        if (first == null) return;
        String last = s.last == null ? VillagerUtil.generateRandomSurname() : s.last;
        t.setCustomName(Component.literal(full(first, last) + ending).withStyle(config().villagerTextFormatting.getFormatting()));
        t.setCustomNameVisible(!config().nameTagNames);
    }

    /** Villager Names has named them already, without looking who it is. */
    private static void illager(Raider r) {
        if (!config().illagerEntityNames) return;
        Boolean man = FirstNames.man(RaiderNameManager.getFirstName(r));
        boolean right = !People.woman(r);
        String first = man != null && man == right ? null : first(right);
        if (first != null && RaiderNameManager.getPlayerName(r) == null) RaiderNameManager.setFirstName(r, first);
        VillagerUtil.updateIllagerNames(r);
    }

    // ---- name plates ---------------------------------------------------------------------

    /** The way Villager Names writes it; null when there is nothing to add. */
    static String job(Villager v) {
        if (!config().professionNames || !v.hasCustomName()) return null;
        VillagerProfession p = v.getVillagerData().getProfession();
        if (p == VillagerProfession.NONE) return null;
        if (p == VillagerProfession.NITWIT) return config().nitwitText;
        String name = BuiltInRegistries.VILLAGER_PROFESSION.getKey(p).getPath();
        name = name.substring(name.indexOf('_') + 1);
        return name.isEmpty() ? null : Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private NameBook() {}
}
