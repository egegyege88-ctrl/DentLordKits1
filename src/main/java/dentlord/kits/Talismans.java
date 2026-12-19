package dentlord.kits;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Талисманы: зачарованные тотемы, дающие эффекты, пока лежат в руке. */
public class Talismans implements Listener, CommandExecutor, TabCompleter {

    enum Type {
        TITAN("titan", "§6§lТалисман Титана", "§6Эпический", 1.0, List.of(
            "§a▪ §f+4 сердца к здоровью",
            "§a▪ §fСопротивление урону I")),
        VLAST("vlast", "§c§lТалисман Власти", "§4§lМИФИЧЕСКИЙ", 1.15, List.of(
            "§a▪ §f+6 сердец к здоровью",
            "§a▪ §fСила II",
            "§a▪ §fСопротивление урону II",
            "§a▪ §fСкорость I и Регенерация I",
            "§a▪ §fОгнестойкость",
            "§a▪ §f+15% к урону")),
        AURORA("aurora", "§b§lТалисман Авроры", "§bРедкий", 1.0, List.of(
            "§a▪ §fСкорость II",
            "§a▪ §fПрыгучесть II",
            "§a▪ §fНочное зрение",
            "§a▪ §fМедленное падение",
            "§a▪ §fСпешка I")),
        DEMENTIA("dementia", "§5§lТалисман Деменции", "§5Эпический", 1.0, List.of(
            "§a▪ §fСила I",
            "§a▪ §fУдар насылает на врага безумие:",
            "§7   иссушение, тошноту, слепоту и замедление",
            "§7   (шанс 40%)")),
        DAMAGE("damage", "§4§lТалисман Урона", "§4Эпический", 1.30, List.of(
            "§a▪ §fСила II",
            "§a▪ §fСпешка II",
            "§a▪ §f+30% к урону")),
        ZHEST("zhest", "§e§lТалисман Жести", "§eЭпический", 1.0, List.of(
            "§a▪ §fСила I",
            "§a▪ §fСопротивление урону I",
            "§a▪ §fВампиризм: 30% нанесённого",
            "§7   урона возвращается здоровьем"));

        final String id;
        final String display;
        final String rarity;
        final double damageMult;
        final List<String> lore;

        Type(String id, String display, String rarity, double damageMult, List<String> lore) {
            this.id = id;
            this.display = display;
            this.rarity = rarity;
            this.damageMult = damageMult;
            this.lore = lore;
        }

        List<PotionEffect> effects() {
            List<PotionEffect> l = new ArrayList<>();
            switch (this) {
                case TITAN -> {
                    l.add(eff(PotionEffectType.HEALTH_BOOST, 1));
                    l.add(eff(PotionEffectType.RESISTANCE, 0));
                }
                case VLAST -> {
                    l.add(eff(PotionEffectType.HEALTH_BOOST, 2));
                    l.add(eff(PotionEffectType.STRENGTH, 1));
                    l.add(eff(PotionEffectType.RESISTANCE, 1));
                    l.add(eff(PotionEffectType.SPEED, 0));
                    l.add(eff(PotionEffectType.REGENERATION, 0));
                    l.add(eff(PotionEffectType.FIRE_RESISTANCE, 0));
                }
                case AURORA -> {
                    l.add(eff(PotionEffectType.SPEED, 1));
                    l.add(eff(PotionEffectType.JUMP_BOOST, 1));
                    l.add(eff(PotionEffectType.NIGHT_VISION, 0));
                    l.add(eff(PotionEffectType.SLOW_FALLING, 0));
                    l.add(eff(PotionEffectType.HASTE, 0));
                }
                case DEMENTIA -> l.add(eff(PotionEffectType.STRENGTH, 0));
                case DAMAGE -> {
                    l.add(eff(PotionEffectType.STRENGTH, 1));
                    l.add(eff(PotionEffectType.HASTE, 1));
                }
                case ZHEST -> {
                    l.add(eff(PotionEffectType.STRENGTH, 0));
                    l.add(eff(PotionEffectType.RESISTANCE, 0));
                }
            }
            return l;
        }

        private static PotionEffect eff(PotionEffectType t, int amp) {
            return new PotionEffect(t, 220, amp, true, false, true);
        }

        static Type byId(String s) {
            for (Type t : values()) if (t.id.equalsIgnoreCase(s)) return t;
            return null;
        }
    }

    private final JavaPlugin plugin;
    private NamespacedKey key;
    private final Random rnd = new Random();
    private final Map<UUID, Set<PotionEffectType>> applied = new HashMap<>();

    public Talismans(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void register() {
        key = new NamespacedKey(plugin, "talisman");
        Bukkit.getPluginManager().registerEvents(this, plugin);
        PluginCommand cmd = plugin.getCommand("talisman");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 10L);
    }

    // ===== предмет =====
    public ItemStack create(Type t) {
        ItemStack it = new ItemStack(Material.TOTEM_OF_UNDYING);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(t.display);
        List<String> lore = new ArrayList<>();
        lore.add("§8§m                              ");
        lore.add("§7Редкость: " + t.rarity);
        lore.add("");
        lore.add("§7Эффекты:");
        lore.addAll(t.lore);
        lore.add("");
        lore.add("§8Держи в руке, чтобы получить силу");
        lore.add("§8§m                              ");
        m.setLore(lore);
        m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(key, PersistentDataType.STRING, t.id);
        it.setItemMeta(m);
        return it;
    }

    private Type of(ItemStack it) {
        if (it == null || it.getType() != Material.TOTEM_OF_UNDYING || !it.hasItemMeta()) return null;
        String id = it.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return id == null ? null : Type.byId(id);
    }

    private Set<Type> active(Player p) {
        Set<Type> s = EnumSet.noneOf(Type.class);
        Type a = of(p.getInventory().getItemInMainHand());
        Type b = of(p.getInventory().getItemInOffHand());
        if (a != null) s.add(a);
        if (b != null) s.add(b);
        return s;
    }

    // ===== эффекты =====
    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Set<Type> act = active(p);
            Map<PotionEffectType, PotionEffect> want = new HashMap<>();
            for (Type t : act) {
                for (PotionEffect e : t.effects()) {
                    PotionEffect cur = want.get(e.getType());
                    if (cur == null || cur.getAmplifier() < e.getAmplifier()) want.put(e.getType(), e);
                }
            }
            Set<PotionEffectType> had = applied.getOrDefault(p.getUniqueId(), Collections.emptySet());
            for (PotionEffectType old : had) {
                if (!want.containsKey(old)) p.removePotionEffect(old);
            }
            for (PotionEffect e : want.values()) p.addPotionEffect(e);
            if (want.isEmpty()) applied.remove(p.getUniqueId());
            else applied.put(p.getUniqueId(), new HashSet<>(want.keySet()));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        Set<PotionEffectType> had = applied.remove(p.getUniqueId());
        if (had != null) for (PotionEffectType t : had) p.removePotionEffect(t);
    }

    // ===== урон =====
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        Set<Type> act = active(p);
        if (act.isEmpty()) return;
        double mult = 1.0;
        for (Type t : act) mult *= t.damageMult;
        if (mult != 1.0) e.setDamage(e.getDamage() * mult);
        if (act.contains(Type.DEMENTIA) && e.getEntity() instanceof LivingEntity v && rnd.nextInt(100) < 40) {
            v.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 80, 1));
            v.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 120, 0));
            v.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0));
            v.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 0));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHitLifesteal(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        if (!active(p).contains(Type.ZHEST)) return;
        double target = p.getHealth() + e.getFinalDamage() * 0.30;
        for (int i = 0; i < 40 && target > p.getHealth(); i++) {
            try {
                p.setHealth(target);
                return;
            } catch (IllegalArgumentException ex) {
                target -= 0.5;
            }
        }
    }

    // Талисман не тратится как обычный тотем бессмертия
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onResurrect(EntityResurrectEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        ItemStack main = p.getInventory().getItemInMainHand();
        ItemStack off = p.getInventory().getItemInOffHand();
        ItemStack used = main.getType() == Material.TOTEM_OF_UNDYING ? main
            : off.getType() == Material.TOTEM_OF_UNDYING ? off : null;
        if (used != null && of(used) != null) e.setCancelled(true);
    }

    // ===== команда /talisman =====
    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("dentlord.admin")) {
            s.sendMessage("§cНет прав.");
            return true;
        }
        if (a.length == 0 || a[0].equalsIgnoreCase("list")) {
            s.sendMessage("§6Талисманы: §f/talisman give <id> [игрок] [кол-во]");
            for (Type t : Type.values()) s.sendMessage(" §8- §e" + t.id + " §7— " + t.display);
            return true;
        }
        if (a[0].equalsIgnoreCase("give") && a.length >= 2) {
            Type t = Type.byId(a[1]);
            if (t == null) {
                s.sendMessage("§cТакого талисмана нет. Список: /talisman list");
                return true;
            }
            Player target = a.length >= 3 ? Bukkit.getPlayerExact(a[2]) : (s instanceof Player pl ? pl : null);
            if (target == null) {
                s.sendMessage("§cИгрок не найден.");
                return true;
            }
            int n = 1;
            if (a.length >= 4) {
                try { n = Math.max(1, Math.min(16, Integer.parseInt(a[3]))); } catch (NumberFormatException ignored) { }
            }
            for (int i = 0; i < n; i++) {
                for (ItemStack left : target.getInventory().addItem(create(t)).values()) {
                    target.getWorld().dropItemNaturally(target.getLocation(), left);
                }
            }
            s.sendMessage("§aВыдано: " + t.display + " §ax" + n + " §7→ §f" + target.getName());
            return true;
        }
        s.sendMessage("§cИспользование: /talisman give <id> [игрок] [кол-во]");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            out.add("give");
            out.add("list");
        } else if (a.length == 2 && a[0].equalsIgnoreCase("give")) {
            for (Type t : Type.values()) out.add(t.id);
        } else if (a.length == 3 && a[0].equalsIgnoreCase("give")) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        }
        String last = a[a.length - 1].toLowerCase();
        out.removeIf(x -> !x.toLowerCase().startsWith(last));
        return out;
    }
}
