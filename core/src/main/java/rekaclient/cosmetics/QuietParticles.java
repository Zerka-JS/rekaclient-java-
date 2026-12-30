package rekaclient.cosmetics;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** What "Fewer particles" removes: the same things as in the Bedrock version. The hits, the potions and the flames stay. */
public final class QuietParticles {
    private static final Set<String> NAMES = new HashSet<>(Arrays.asList(
        // Leaves and what floats in the air
        "cherry_leaves", "pale_oak_leaves", "red_poplar_leaves", "orange_poplar_leaves", "yellow_poplar_leaves", "tinted_leaves", "falling_spore_blossom", "spore_blossom_air", "mycelium", "firefly",
        // Smoke
        "smoke", "large_smoke", "white_smoke", "campfire_cosy_smoke", "campfire_signal_smoke", "lava",
        // Explosions
        "explosion", "explosion_emitter", "poof", "cloud", "gust", "small_gust", "gust_emitter_large", "gust_emitter_small", "dust_plume",
        // Water, and what falls from the ceilings
        "rain", "splash", "fishing", "bubble", "bubble_pop", "bubble_column_up", "current_down", "underwater", "dripping_water", "falling_water", "dripping_lava", "falling_lava", "landing_lava", "dripping_honey", "falling_honey",
        "landing_honey", "falling_nectar", "dripping_obsidian_tear", "falling_obsidian_tear", "landing_obsidian_tear", "dripping_dripstone_lava", "falling_dripstone_lava", "dripping_dripstone_water", "falling_dripstone_water",
        // Portals and enchanting tables
        "portal", "reverse_portal", "enchant"));

    private QuietParticles() {}

    /** With the names of the newest version of the game, without "minecraft:". */
    public static boolean hides(String particle) { return NAMES.contains(particle); }
}
