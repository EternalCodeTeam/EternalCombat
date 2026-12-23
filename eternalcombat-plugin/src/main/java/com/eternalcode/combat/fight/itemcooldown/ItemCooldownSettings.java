package com.eternalcode.combat.fight.itemcooldown;

import com.eternalcode.multification.notice.Notice;
import eu.okaeri.configs.OkaeriConfig;
import eu.okaeri.configs.annotation.Comment;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.Material;

public class ItemCooldownSettings extends OkaeriConfig {

    @Comment("# Set to true to enable item cooldowns")
    public boolean enabled = false;

    @Comment({
        "# Should cooldowns start only during combat?",
        "# Set to false to make them work all the time, even without a fight"
    })
    public boolean onlyDuringCombat = true;

    @Comment({
        "# Should cooldowns be cleared when the combat ends?",
        "# Set to false to keep them until their time runs out, even after rejoining the server",
        "# Works only if onlyDuringCombat is set to true, otherwise cooldowns are never cleared early"
    })
    public boolean clearAfterCombat = true;

    @Comment({
        "# Items that go on cooldown after being used, in format: MATERIAL: \"duration\"",
        "# An item is used when a player hits with it, eats, drinks, throws, shoots, places it or mines with it",
        "# While on cooldown, the item can't be used with right click and can't deal melee damage",
        "# Ender pearls, riptide tridents and spear lunges have their own cooldowns in the sections above",
        "# List of materials: https://jd.papermc.io/paper/org/bukkit/Material.html"
    })
    public Map<Material, Duration> cooldowns = defaultCooldowns();

    @Comment({
        "# Message sent when a player tries to use an item that is on cooldown",
        "# Available placeholder: {TIME} - remaining time left to use the item again"
    })
    public Notice itemOnCooldown = Notice.builder()
        .actionBar("<red>You must wait {TIME} before using this item again!")
        .build();

    private static Map<Material, Duration> defaultCooldowns() {
        Map<Material, Duration> cooldowns = new LinkedHashMap<>();
        cooldowns.put(Material.DIAMOND_SWORD, Duration.ofSeconds(5));
        cooldowns.put(Material.GOLDEN_APPLE, Duration.ofSeconds(3));
        return cooldowns;
    }
}
