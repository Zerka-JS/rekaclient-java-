package rekaclient.legacy;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import rekaclient.Reka;

/** Gives the names of today to what this version calls otherwise, and hides the one of the account. */
public final class Names {
    private static final Map<String, String> ENTITIES = new HashMap<>(), PARTICLES = new HashMap<>();
    static {
        String[] entities = {"PrimedTnt", "tnt", "XPOrb", "experience_orb", "PigZombie", "zombified_piglin", "LavaSlime", "magma_cube", "EntityHorse", "horse", "VillagerGolem", "iron_golem", "SnowMan", "snow_golem",
            "Ozelot", "ocelot", "MushroomCow", "mooshroom", "WitherBoss", "wither", "ThrownEnderpearl", "ender_pearl", "EyeOfEnderSignal", "eye_of_ender", "ThrownExpBottle", "experience_bottle",
            "ThrownPotion", "splash_potion", "FireworksRocketEntity", "firework_rocket", "FallingSand", "falling_block", "MinecartRideable", "minecart", "LeashKnot", "leash_knot"};
        for (int i = 0; i < entities.length; i += 2) ENTITIES.put(entities[i], entities[i + 1]);
        String[] particles = {"explode", "poof", "largeexplode", "explosion", "hugeexplosion", "explosion_emitter", "wake", "fishing", "suspended", "underwater", "depthsuspend", "underwater", "smoke", "smoke",
            "largesmoke", "large_smoke", "dripWater", "dripping_water", "dripLava", "dripping_lava", "townaura", "mycelium", "enchantmenttable", "enchant", "droplet", "rain", "snowshovel", "white_smoke"};
        for (int i = 0; i < particles.length; i += 2) PARTICLES.put(particles[i], particles[i + 1]);
    }

    private Names() {}

    static String of(Entity entity) {
        if (entity instanceof PlayerEntity) return "player";
        String name = EntityType.getId(entity);
        if (name == null) return "";
        String known = ENTITIES.get(name);
        return known != null ? known : name.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }

    static String of(ItemStack item) {
        if (item == null || item.getItem() == null) return "";
        if (item.getItem() == Items.field_8574 && (item.getDamage() & 0x4000) != 0) return "splash_potion";
        Object name = Item.field_0_8616.method_10221(item.getItem());
        return name == null ? "" : name.toString().replaceFirst("^minecraft:", "");
    }

    public static String ofParticle(String name) {
        String known = PARTICLES.get(name);
        return known != null ? known : name;
    }

    // ---------- The name of the account, in every text of the game

    public static String hide(String text) {
        boolean isOn = text != null && Reka.mods != null && Reka.mods.nick.isOn() && Reka.game.playerName.length() >= 3;
        return isOn ? Reka.mods.nick.hide(text) : text;
    }
}
