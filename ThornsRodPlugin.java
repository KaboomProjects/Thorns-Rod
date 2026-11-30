package de.thornsrod;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.Material;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;

import java.util.List;

public class ThornsRodPlugin extends JavaPlugin implements Listener {

    private NamespacedKey rodKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        rodKey = new NamespacedKey(this, "thornsrod");
        getServer().getPluginManager().registerEvents(this, this);
    }

    private ItemStack createRod() {
        ItemStack rod = new ItemStack(Material.FISHING_ROD);
        ItemMeta meta = rod.getItemMeta();
        meta.displayName(Component.text("Thornsrod", NamedTextColor.DARK_GREEN)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("Rechtsklick auf einen anvisierten Spieler", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("=> Thorns-Schaden", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false)));
        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(rodKey, PersistentDataType.BYTE, (byte) 1);
        rod.setItemMeta(meta);
        return rod;
    }

    private boolean isThornsRod(ItemStack item) {
        if (item == null || item.getType() != Material.FISHING_ROD || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(rodKey, PersistentDataType.BYTE);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Nur Spieler koennen den Befehl benutzen.");
            return true;
        }
        if (!player.hasPermission("thornsrod.give")) {
            player.sendMessage(Component.text("Keine Berechtigung.", NamedTextColor.RED));
            return true;
        }
        player.getInventory().addItem(createRod());
        player.sendMessage(Component.text("Du hast die Thornsrod erhalten.", NamedTextColor.GREEN));
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!isThornsRod(item)) return;

        // Normales Angel-Auswerfen verhindern
        event.setUseItemInHand(Event.Result.DENY);
        event.setCancelled(true);

        if (!player.hasPermission("thornsrod.use")) return;
        if (player.hasCooldown(item)) return;

        double range = getConfig().getDouble("range", 30.0);
        double damage = getConfig().getDouble("damage", 4.0);
        int cooldown = getConfig().getInt("cooldown-ticks", 20);

        Location eye = player.getEyeLocation();
        RayTraceResult result = player.getWorld().rayTraceEntities(
                eye, eye.getDirection(), range, 0.3,
                e -> e instanceof Player && !e.equals(player));

        if (result == null || !(result.getHitEntity() instanceof Player target)) {
            player.sendActionBar(Component.text("Kein Spieler im Fadenkreuz", NamedTextColor.GRAY));
            return;
        }

        DamageSource source = DamageSource.builder(DamageType.THORNS)
                .withCausingEntity(player)
                .withDirectEntity(player)
                .build();
        target.damage(damage, source);

        if (cooldown > 0) player.setCooldown(item, cooldown);
        player.sendActionBar(Component.text("Thorns-Schaden an " + target.getName(), NamedTextColor.DARK_GREEN));
    }
}
