package dentlord.kits;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Сферы-кубики (головы): работают, пока лежат во второй руке. */
public class Spheres implements Listener {

    enum Kind {
        YAROST("yarost", "§c§lСфера Ярости", Material.PIGLIN_HEAD, List.of(
            "§a▪ §fСила I",
            "§a▪ §fСпешка I")),
        BRIZ("briz", "§b§lСфера Бриза", Material.SKELETON_SKULL, List.of(
            "§a▪ §fСкорость II",
            "§a▪ §fПрыгучесть I")),
        GRANIT("granit", "§7§lСфера Гранита", Material.ZOMBIE_HEAD, List.of(
            "§a▪ §f+2 сердца к здоровью",
            "§a▪ §fСопротивление урону I")),
        RASSVET("rassvet", "§e§lСфера Рассвета", Material.PLAYER_HEAD, List.of(
            "§a▪ §fРегенерация I",
            "§a▪ §fПоглощение I")),
        BURYA("burya", "§3§lСфера Бури", Material.CREEPER_HEAD, List.of(
            "§a▪ §fСкорость I",
            "§a▪ §fСила I",
            "§a▪ §fОгнестойкость")),
        TEN("ten", "§8§lСфера Тени", Material.WITHER_SKELETON_SKULL, List.of(
            "§a▪ §fСила II",
            "§a▪ §fНочное зрение")),
        BEZDNA("bezdna", "§5§lСфера Бездны", Material.DRAGON_HEAD, List.of(
            "§a▪ §f+4 сердца к здоровью",
            "§a▪ §fСила II",
            "§a▪ §fСопротивление урону I",
            "§a▪ §fСкорость I",
            "§a▪ §fРегенерация I"));

        final String id;
        final String display;
        final Material head;
        final List<String> lore;

        Kind(String id, String display, Material head, List<String> lore) {
            this.id = id;
            this.display = display;
            this.head = head;
            this.lore = lore;
        }

        List<PotionEffect> effects() {
            List<PotionEffect> l = new ArrayList<>();
            switch (this) {
                case YAROST -> {
                    l.add(eff(PotionEffectType.STRENGTH, 0));
                    l.add(eff(PotionEffectType.HASTE, 0));
                }
                case BRIZ -> {
                    l.add(eff(PotionEffectType.SPEED, 1));
                    l.add(eff(PotionEffectType.JUMP_BOOST, 0));
                }
                case GRANIT -> {
                    l.add(eff(PotionEffectType.HEALTH_BOOST, 0));
                    l.add(eff(PotionEffectType.RESISTANCE, 0));
                }
                case RASSVET -> {
                    l.add(eff(PotionEffectType.REGENERATION, 0));
                    l.add(eff(PotionEffectType.ABSORPTION, 0));
                }
                case BURYA -> {
                    l.add(eff(PotionEffectType.SPEED, 0));
                    l.add(eff(PotionEffectType.STRENGTH, 0));
                    l.add(eff(PotionEffectType.FIRE_RESISTANCE, 0));
                }
                case TEN -> {
                    l.add(eff(PotionEffectType.STRENGTH, 1));
                    l.add(eff(PotionEffectType.NIGHT_VISION, 0));
                }
                case BEZDNA -> {
                    l.add(eff(PotionEffectType.HEALTH_BOOST, 1));
                    l.add(eff(PotionEffectType.STRENGTH, 1));
                    l.add(eff(PotionEffectType.RESISTANCE, 0));
                    l.add(eff(PotionEffectType.SPEED, 0));
                    l.add(eff(PotionEffectType.REGENERATION, 0));
                }
            }
            return l;
        }

        private static PotionEffect eff(PotionEffectType t, int amp) {
            return new PotionEffect(t, 220, amp, true, false, true);
        }

        static Kind byId(String s) {
            for (Kind k : values()) if (k.id.equalsIgnoreCase(s)) return k;
            return null;
        }
    }

    private final JavaPlugin plugin;
    private NamespacedKey key;
    private final Map<UUID, Set<PotionEffectType>> applied = new HashMap<>();

    public Spheres(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void register() {
        key = new NamespacedKey(plugin, "cube_sphere");
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 10L);
    }

    public static List<String> ids() {
        List<String> l = new ArrayList<>();
        for (Kind k : Kind.values()) l.add(k.id);
        return l;
    }

    /** Создаёт сферу-кубик по id, либо null если такого id нет. */
    public ItemStack create(String id) {
        Kind k = Kind.byId(id);
        if (k == null) return null;
        ItemStack it = new ItemStack(k.head);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(k.display);
        List<String> lore = new ArrayList<>();
        lore.add("§8§m                              ");
        lore.add("§7Эффекты:");
        lore.addAll(k.lore);
        lore.add("");
        lore.add("§8Возьми во вторую руку, чтобы получить силу");
        lore.add("§8§m                              ");
        m.setLore(lore);
        m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(key, PersistentDataType.STRING, k.id);
        it.setItemMeta(m);
        return it;
    }

    private Kind of(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        String id = it.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return id == null ? null : Kind.byId(id);
    }

    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Kind k = of(p.getInventory().getItemInOffHand());
            Map<PotionEffectType, PotionEffect> want = new HashMap<>();
            if (k != null) for (PotionEffect e : k.effects()) want.put(e.getType(), e);
            Set<PotionEffectType> had = applied.getOrDefault(p.getUniqueId(), Collections.emptySet());
            for (PotionEffectType old : had) {
                if (!want.containsKey(old)) p.removePotionEffect(old);
            }
            for (PotionEffect e : want.values()) p.addPotionEffect(e);
            if (want.isEmpty()) applied.remove(p.getUniqueId());
            else applied.put(p.getUniqueId(), new HashSet<>(want.keySet()));
        }
    }

    // Сфера не должна ставиться как блок
    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (of(e.getItemInHand()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        Set<PotionEffectType> had = applied.remove(p.getUniqueId());
        if (had != null) for (PotionEffectType t : had) p.removePotionEffect(t);
    }
}
