package com.eternalcode.combat.fight.itemcooldown;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Material;

public class ItemCooldownService {

    private final Map<UUID, Map<Material, Instant>> cooldowns = new ConcurrentHashMap<>();

    public void startCooldown(UUID player, Material material, Duration duration) {
        this.cooldowns
            .computeIfAbsent(player, key -> new ConcurrentHashMap<>())
            .put(material, Instant.now().plus(duration));
    }

    public Duration getRemainingCooldown(UUID player, Material material) {
        Instant expiration = this.cooldowns.getOrDefault(player, Map.of()).get(material);

        if (expiration == null) {
            return Duration.ZERO;
        }

        Duration remaining = Duration.between(Instant.now(), expiration);
        return remaining.isNegative() ? Duration.ZERO : remaining;
    }

    public Set<Material> clearCooldowns(UUID player) {
        Map<Material, Instant> removed = this.cooldowns.remove(player);
        return removed == null ? Set.of() : removed.keySet();
    }
}
