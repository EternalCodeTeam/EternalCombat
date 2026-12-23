package com.eternalcode.combat.fight.itemcooldown;

import com.eternalcode.combat.config.implementation.PluginConfig;
import com.eternalcode.combat.fight.FightManager;
import com.eternalcode.combat.fight.event.FightUntagEvent;
import com.eternalcode.combat.notification.NoticeService;
import com.eternalcode.combat.util.DurationUtil;
import com.eternalcode.commons.bukkit.scheduler.MinecraftScheduler;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerStatisticIncrementEvent;
import org.bukkit.inventory.ItemStack;

public class ItemCooldownController implements Listener {

    private static final long MILLIS_PER_TICK = 50L;

    private final PluginConfig pluginConfig;
    private final ItemCooldownService itemCooldownService;
    private final FightManager fightManager;
    private final NoticeService noticeService;
    private final MinecraftScheduler scheduler;
    private final Server server;

    public ItemCooldownController(
        PluginConfig pluginConfig,
        ItemCooldownService itemCooldownService,
        FightManager fightManager,
        NoticeService noticeService,
        MinecraftScheduler scheduler,
        Server server
    ) {
        this.pluginConfig = pluginConfig;
        this.itemCooldownService = itemCooldownService;
        this.fightManager = fightManager;
        this.noticeService = noticeService;
        this.scheduler = scheduler;
        this.server = server;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    void onItemUse(PlayerStatisticIncrementEvent event) {
        if (!this.pluginConfig.itemCooldown.enabled || event.getStatistic() != Statistic.USE_ITEM) {
            return;
        }

        Material material = event.getMaterial();
        if (material == null) {
            return;
        }

        Duration cooldown = this.pluginConfig.itemCooldown.cooldowns.get(material);
        if (cooldown == null || cooldown.isZero() || cooldown.isNegative()) {
            return;
        }

        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        if (this.pluginConfig.itemCooldown.onlyDuringCombat && !this.fightManager.isInCombat(playerId)) {
            return;
        }

        this.itemCooldownService.startCooldown(playerId, material, cooldown);

        this.scheduler.run(player, () -> this.showCooldown(player, material));
    }

    @EventHandler(priority = EventPriority.HIGH)
    void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        ItemStack item = event.getItem();
        if (item == null || event.useItemInHand() == Event.Result.DENY) {
            return;
        }

        if (this.isBlocked(event.getPlayer(), item.getType())) {
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    void onAttack(EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            return;
        }

        if (!(event.getDamager() instanceof Player player)) {
            return;
        }

        if (this.isBlocked(player, player.getInventory().getItemInMainHand().getType())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    void onUntag(FightUntagEvent event) {
        if (!this.shouldClearAfterCombat()) {
            return;
        }

        UUID playerId = event.getPlayer();
        Set<Material> materials = this.itemCooldownService.clearCooldowns(playerId);
        Player player = this.server.getPlayer(playerId);

        if (player == null || materials.isEmpty()) {
            return;
        }

        this.scheduler.run(player, () -> materials.forEach(material -> player.setCooldown(material, 0)));
    }

    @EventHandler
    void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();

        if (this.shouldClearAfterCombat()) {
            this.itemCooldownService.clearCooldowns(playerId);
            return;
        }

        this.itemCooldownService.removeExpiredCooldowns(playerId);
    }

    @EventHandler
    void onJoin(PlayerJoinEvent event) {
        this.showCooldowns(event.getPlayer());
    }

    @EventHandler
    void onRespawn(PlayerRespawnEvent event) {
        this.showCooldowns(event.getPlayer());
    }

    private boolean isBlocked(Player player, Material material) {
        if (!this.pluginConfig.itemCooldown.enabled) {
            return false;
        }

        UUID playerId = player.getUniqueId();
        Duration remaining = this.itemCooldownService.getRemainingCooldown(playerId, material);
        if (remaining.isZero()) {
            return false;
        }

        if (this.shouldClearAfterCombat() && !this.fightManager.isInCombat(playerId)) {
            return false;
        }

        this.noticeService.create()
            .player(playerId)
            .notice(this.pluginConfig.itemCooldown.itemOnCooldown)
            .placeholder("{TIME}", DurationUtil.format(remaining, false))
            .send();

        return true;
    }

    private boolean shouldClearAfterCombat() {
        return this.pluginConfig.itemCooldown.onlyDuringCombat && this.pluginConfig.itemCooldown.clearAfterCombat;
    }

    private void showCooldowns(Player player) {
        Set<Material> materials = this.itemCooldownService.getMaterials(player.getUniqueId());

        if (!this.pluginConfig.itemCooldown.enabled || materials.isEmpty()) {
            return;
        }

        this.scheduler.run(player, () -> materials.forEach(material -> this.showCooldown(player, material)));
    }

    private void showCooldown(Player player, Material material) {
        Duration remaining = this.itemCooldownService.getRemainingCooldown(player.getUniqueId(), material);

        if (!remaining.isZero()) {
            player.setCooldown(material, this.toTicks(remaining));
        }
    }

    private int toTicks(Duration duration) {
        return (int) Math.min(Integer.MAX_VALUE, Math.ceilDiv(duration.toMillis(), MILLIS_PER_TICK));
    }
}
