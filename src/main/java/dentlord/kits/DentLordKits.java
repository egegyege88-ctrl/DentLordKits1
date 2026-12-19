package dentlord.kits;

import org.bukkit.*;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class DentLordKits extends JavaPlugin implements CommandExecutor, TabCompleter, Listener {

    // ===== ПРИВИЛЕГИИ (индекс = уровень кита) =====
    record Rank(String id, String name, String color, int price, String shulker) {}

    static final List<Rank> RANKS = List.of(
        new Rank("pvp", "Смертоносец", "§c", 0, "RED"),
        new Rank("vip", "Вип", "§a", 10, "LIME"),
        new Rank("creative", "Креатив", "§b", 99, "LIGHT_BLUE"),
        new Rank("moder", "Модер", "§9", 199, "BLUE"),
        new Rank("major", "Мажор", "§e", 349, "YELLOW"),
        new Rank("monster", "Монстер", "§2", 599, "GREEN"),
        new Rank("titan", "Титан", "§5", 899, "PURPLE"),
        new Rank("legend", "Легенда", "§6", 1299, "ORANGE"),
        new Rank("gladmin", "Гл.Админ", "§c", 1999, "RED"),
        new Rank("glava", "Глава", "§4", 2999, "BROWN"),
        new Rank("op", "Оп", "§c", 4499, "PINK"),
        new Rank("phoenix", "PHOENIX", "§6", 5000, "ORANGE"),
        new Rank("administrator", "ADMINISTRATOR", "§3", 6500, "CYAN"),
        new Rank("operator", "OPERATOR", "§d", 10000, "MAGENTA")
    );
    static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
    static final int CLOSE_SLOT = 40;
    static final int[] COLORS = {0xE02020, 0x55FF55, 0x55FFFF, 0x5555FF, 0xFFFF55, 0x00AA00, 0xAA00AA,
        0xFFAA00, 0xFF5555, 0xAA0000, 0xFF69B4, 0xFF8C00, 0x00AAAA, 0xFF55FF};

    // ===== СФЕРЫ =====
    record Sphere(String id, String name, String color, Material mat, int cd, String desc) {}

    static final List<Sphere> SPHERES = List.of(
        new Sphere("smertonosets", "Сфера Смертоносца", "§4", Material.NETHER_STAR, 45, "Сила III и Скорость II на 15 сек"),
        new Sphere("death", "Сфера Смерти", "§8", Material.ECHO_SHARD, 60, "Бьёт и иссушает врагов в радиусе 6 блоков"),
        new Sphere("winner", "Сфера Победителя", "§6", Material.HEART_OF_THE_SEA, 60, "Регенерация, поглощение и защита"),
        new Sphere("damage", "Сфера Урона", "§c", Material.FIRE_CHARGE, 50, "Сила IV на 10 сек"),
        new Sphere("znati", "Сфера Знати", "§5", Material.AMETHYST_SHARD, 50, "Защита II и огнестойкость"),
        new Sphere("destiya", "Сфера Дестия", "§b", Material.ENDER_EYE, 20, "Рывок вперёд на 12 блоков"),
        new Sphere("asti", "Сфера Асти", "§f", Material.PRISMARINE_CRYSTALS, 40, "Невидимость и Скорость III на 8 сек")
    );

    static final List<String> POTIONS = List.of("pobeditel", "assasin", "ubiystvo", "sila");

    private NamespacedKey sphereKey;
    private Spheres spheres;
    private Talismans talismans;

    static final int[] TAL_TIER = {4, 6, 8, 9, 10, 12};
    static final Talismans.Type[] TAL_ORDER = {Talismans.Type.TITAN, Talismans.Type.AURORA,
        Talismans.Type.DAMAGE, Talismans.Type.ZHEST, Talismans.Type.DEMENTIA, Talismans.Type.VLAST};
    private File dataFile;
    private YamlConfiguration data;
    private final Map<String, Long> sphereCd = new HashMap<>();

    static class MenuHolder implements InventoryHolder {
        public Inventory getInventory() { return null; }
    }

    static class PreviewHolder implements InventoryHolder {
        final int tier;
        PreviewHolder(int tier) { this.tier = tier; }
        public Inventory getInventory() { return null; }
    }

    @Override
    public void onEnable() {
        sphereKey = new NamespacedKey(this, "sphere");
        getDataFolder().mkdirs();
        dataFile = new File(getDataFolder(), "data.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);
        for (String n : new String[]{"kit", "kits", "dlitem"}) {
            PluginCommand pc = getCommand(n);
            if (pc == null) continue;
            pc.setExecutor(this);
            if (n.equals("dlitem")) pc.setTabCompleter(this);
        }
        Bukkit.getPluginManager().registerEvents(this, this);
        spheres = new Spheres(this);
        spheres.register();
        talismans = new Talismans(this);
        talismans.register();
    }

    // ===== КОМАНДЫ =====
    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (c.getName().equalsIgnoreCase("kit") || c.getName().equalsIgnoreCase("kits")) {
            if (!(s instanceof Player p)) { s.sendMessage("Только для игроков."); return true; }
            openMenu(p);
            return true;
        }
        // /dlitem <sphere|potion> <id> [игрок] [кол-во]
        if (!s.hasPermission("dentlord.admin")) { s.sendMessage("§cНет прав."); return true; }
        if (a.length < 2) { s.sendMessage("§c/dlitem <cube|sphere|potion> <id> [игрок] [кол-во]"); return true; }
        Player target = a.length >= 3 ? Bukkit.getPlayer(a[2]) : (s instanceof Player pl ? pl : null);
        if (target == null) { s.sendMessage("§cИгрок не найден."); return true; }
        int amount = 1;
        if (a.length >= 4) { try { amount = Math.max(1, Math.min(64, Integer.parseInt(a[3]))); } catch (NumberFormatException ignored) {} }
        ItemStack it = null;
        if (a[0].equalsIgnoreCase("sphere")) it = sphere(a[1].toLowerCase());
        else if (a[0].equalsIgnoreCase("potion")) it = potion(a[1].toLowerCase());
        else if (a[0].equalsIgnoreCase("cube")) it = spheres.create(a[1].toLowerCase());
        if (it == null) { s.sendMessage("§cТакого предмета нет."); return true; }
        for (int i = 0; i < amount; i++) giveOrDrop(target, it.clone());
        s.sendMessage("§aВыдано: " + amount + " шт. игроку " + target.getName());
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) { out.add("cube"); out.add("sphere"); out.add("potion"); }
        else if (a.length == 2) {
            if (a[0].equalsIgnoreCase("cube")) out.addAll(Spheres.ids());
            else if (a[0].equalsIgnoreCase("sphere")) SPHERES.forEach(x -> out.add(x.id()));
            else if (a[0].equalsIgnoreCase("potion")) out.addAll(POTIONS);
        }
        else if (a.length == 3) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        out.removeIf(x -> !x.toLowerCase().startsWith(a[a.length - 1].toLowerCase()));
        return out;
    }

    // ===== МЕНЮ =====
    private ItemStack filler(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.setDisplayName(" ");
        it.setItemMeta(im);
        return it;
    }

    private List<String> contents(int t) {
        String pre = (t == 0 || t >= 4) ? "§8Незеритовая" : "§bАлмазная";
        int prot = t == 0 ? 4 : t < 3 ? 3 : t < 9 ? 4 : t < 12 ? 5 : 6;
        int sharp = t == 0 ? 5 : 4 + t / 4;
        int totems = t == 0 ? 2 : 1 + t / 6;
        int egap = t == 0 ? 8 : (t >= 3 ? t : 0);
        int spheres = (t >= 3 ? 1 : 0) + (t >= 4 ? 1 : 0) + (t >= 5 ? 1 : 0) + (t >= 6 ? 1 : 0)
            + (t >= 8 ? 1 : 0) + (t >= 10 ? 1 : 0) + (t >= 12 ? 1 : 0);
        List<String> l = new ArrayList<>();
        l.add("§7Броня: " + pre + " §7(Защита " + prot + ")");
        l.add("§7Меч: §fОстрота " + sharp);
        l.add("§7Тотемов бессмертия: §f" + totems);
        if (egap > 0) l.add("§7Зачарованных яблок: §f" + egap);
        if (spheres > 0) l.add("§7Сфер: §f" + spheres);
        int tals = t >= 6 ? 2 : (t >= 4 ? 1 : 0);
        if (tals > 0) l.add("§7Талисманов: §f" + tals);
        return l;
    }

    private void openMenu(Player p) {
        Inventory inv = Bukkit.createInventory(new MenuHolder(), 45, "§8§l» §bКиты §3DentLord §8§l«");
        ItemStack dark = filler(Material.BLACK_STAINED_GLASS_PANE);
        ItemStack blue = filler(Material.CYAN_STAINED_GLASS_PANE);
        ItemStack gray = filler(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 0; i < 45; i++) inv.setItem(i, gray);
        for (int i = 0; i < 9; i++) {
            inv.setItem(i, i % 2 == 0 ? dark : blue);
            inv.setItem(36 + i, i % 2 == 0 ? dark : blue);
        }

        int ready = 0;
        for (int t = 0; t < RANKS.size(); t++) {
            Rank r = RANKS.get(t);
            boolean can = canUse(p, t);
            long left = can ? remaining(p, t) : 0;
            boolean ok = can && left <= 0;
            if (ok) ready++;

            ItemStack it = new ItemStack(Material.LEATHER_CHESTPLATE);
            LeatherArmorMeta m = (LeatherArmorMeta) it.getItemMeta();
            m.setColor(Color.fromRGB(COLORS[t]));
            m.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_DYE);
            m.setDisplayName(r.color() + "§l" + (t == 0 ? "PVP" : r.name()));

            List<String> lore = new ArrayList<>();
            lore.add("§8§m                              ");
            lore.add(t == 0 ? "§7Привилегия: §aДоступен всем" : "§7Привилегия: " + r.color() + r.name());
            if (t > 0) lore.add("§7Цена привилегии: §f" + r.price() + " руб.");
            lore.add("");
            lore.addAll(contents(t));
            lore.add("");
            lore.add("§7Получить можно: §f1 раз в 24 часа");
            lore.add("§8§m                              ");
            if (!can) {
                lore.add("§c✖ Нужна привилегия " + r.color() + r.name());
            } else if (left > 0) {
                lore.add("§e⌛ Будет доступен через §f" + fmt(left));
            } else {
                lore.add("§a✔ Кит готов к получению!");
            }
            lore.add("§8Нажми, чтобы посмотреть содержимое");
            m.setLore(lore);
            if (ok) m.setEnchantmentGlintOverride(true);
            it.setItemMeta(m);
            inv.setItem(SLOTS[t], it);
        }

        ItemStack info = new ItemStack(Material.BOOK);
        ItemMeta im = info.getItemMeta();
        im.setDisplayName("§b§lКиты DentLord");
        im.setLore(List.of(
            "§7Чем выше привилегия, тем",
            "§7сильнее кит.",
            "",
            "§7Каждый кит можно получить",
            "§7раз в §f24 часа§7.",
            "",
            "§7Готово к получению: §a" + ready + "§7/§f" + RANKS.size()));
        info.setItemMeta(im);
        inv.setItem(4, info);

        ItemStack close = new ItemStack(Material.BARRIER);
        ItemMeta cm = close.getItemMeta();
        cm.setDisplayName("§cЗакрыть");
        close.setItemMeta(cm);
        inv.setItem(CLOSE_SLOT, close);

        p.playSound(p.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 0.6f, 1.2f);
        p.openInventory(inv);
    }

    // ===== ОКНО С СОДЕРЖИМЫМ КИТА =====
    private void openPreview(Player p, int t) {
        Rank r = RANKS.get(t);
        String title = r.color() + "§l" + (t == 0 ? "PVP" : r.name());
        Inventory inv = Bukkit.createInventory(new PreviewHolder(t), 54, "§8§l» " + title + " §8§lкит «");
        ItemStack dark = filler(Material.BLACK_STAINED_GLASS_PANE);
        ItemStack blue = filler(Material.CYAN_STAINED_GLASS_PANE);
        ItemStack gray = filler(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 0; i < 54; i++) inv.setItem(i, gray);
        for (int i = 0; i < 9; i++) {
            inv.setItem(i, i % 2 == 0 ? dark : blue);
            inv.setItem(36 + i, i % 2 == 0 ? dark : blue);
            inv.setItem(45 + i, i % 2 == 0 ? dark : blue);
        }

        // шапка: нагрудник привилегии
        ItemStack head = new ItemStack(Material.LEATHER_CHESTPLATE);
        LeatherArmorMeta hm = (LeatherArmorMeta) head.getItemMeta();
        hm.setColor(Color.fromRGB(COLORS[t]));
        hm.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_DYE);
        hm.setDisplayName(title);
        hm.setLore(List.of(
            "§7Привилегия: " + (t == 0 ? "§aДоступен всем" : r.color() + r.name()),
            "§7Ниже — всё, что входит в кит"));
        head.setItemMeta(hm);
        inv.setItem(4, head);

        // содержимое кита
        ItemStack kit = buildKit(t);
        BlockStateMeta km = (BlockStateMeta) kit.getItemMeta();
        Inventory content = ((ShulkerBox) km.getBlockState()).getInventory();
        int slot = 9;
        for (ItemStack it : content.getContents()) {
            if (it == null) continue;
            if (slot >= 36) break;
            inv.setItem(slot++, it.clone());
        }

        // назад
        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta bm = back.getItemMeta();
        bm.setDisplayName("§7« Назад к списку китов");
        back.setItemMeta(bm);
        inv.setItem(45, back);

        // кнопка забрать
        boolean can = canUse(p, t);
        long left = can ? remaining(p, t) : 0;
        ItemStack btn;
        ItemMeta m;
        List<String> lore = new ArrayList<>();
        if (!can) {
            btn = new ItemStack(Material.RED_CONCRETE);
            m = btn.getItemMeta();
            m.setDisplayName("§c§l✖ Нужна привилегия " + r.color() + r.name());
            lore.add("§7Цена привилегии: §f" + r.price() + " руб.");
        } else if (left > 0) {
            btn = new ItemStack(Material.YELLOW_CONCRETE);
            m = btn.getItemMeta();
            m.setDisplayName("§e§l⌛ Кит уже получен");
            lore.add("§7Следующий кит через §f" + fmt(left));
        } else {
            btn = new ItemStack(Material.LIME_CONCRETE);
            m = btn.getItemMeta();
            m.setDisplayName("§a§l✔ Забрать кит");
            lore.add("§7Следующий кит через §f24 часа");
            lore.add("");
            lore.add("§aНажми, чтобы получить!");
            m.setEnchantmentGlintOverride(true);
        }
        m.setLore(lore);
        btn.setItemMeta(m);
        inv.setItem(49, btn);

        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        InventoryHolder h = e.getInventory().getHolder();
        if (!(h instanceof MenuHolder) && !(h instanceof PreviewHolder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;

        if (h instanceof PreviewHolder ph) {
            if (e.getSlot() == 45) { openMenu(p); return; }
            if (e.getSlot() == 49) { giveKit(p, ph.tier); }
            return;
        }

        if (e.getSlot() == CLOSE_SLOT) { p.closeInventory(); return; }
        for (int t = 0; t < SLOTS.length; t++) {
            if (SLOTS[t] == e.getSlot()) { openPreview(p, t); return; }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        InventoryHolder h = e.getInventory().getHolder();
        if (h instanceof MenuHolder || h instanceof PreviewHolder) e.setCancelled(true);
    }

    // ===== ВЫДАЧА КИТА =====
    private boolean canUse(Player p, int tier) {
        if (tier == 0) return true;
        for (int j = tier; j < RANKS.size(); j++) {
            if (p.hasPermission("kit." + RANKS.get(j).id())) return true;
        }
        return false;
    }

    private int cooldownMin(int tier) { return 24 * 60; }

    private long remaining(Player p, int tier) {
        long last = data.getLong(p.getUniqueId() + "." + RANKS.get(tier).id(), 0L);
        return last + cooldownMin(tier) * 60_000L - System.currentTimeMillis();
    }

    private String fmt(long ms) {
        long s = Math.max(0, ms / 1000);
        return (s / 3600) + "ч " + ((s % 3600) / 60) + "м " + (s % 60) + "с";
    }

    private void giveKit(Player p, int tier) {
        Rank r = RANKS.get(tier);
        if (!canUse(p, tier)) {
            p.sendMessage("§cЭтот кит доступен с привилегии " + r.color() + r.name() + "§c.");
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }
        long left = remaining(p, tier);
        if (left > 0) {
            p.sendMessage("§cКит будет доступен через §f" + fmt(left));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }
        data.set(p.getUniqueId() + "." + r.id(), System.currentTimeMillis());
        try { data.save(dataFile); } catch (IOException ex) { ex.printStackTrace(); }
        giveOrDrop(p, buildKit(tier));
        p.sendMessage("§aТы получил " + r.color() + "Kit " + (tier == 0 ? "PVP" : r.name()) + "§a! §7Следующий кит через §f24 часа§7.");
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        p.closeInventory();
    }

    private void giveOrDrop(Player p, ItemStack it) {
        p.getInventory().addItem(it).values().forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
    }

    // ===== СОСТАВ КИТА =====
    private ItemStack buildKit(int t) {
        Rank r = RANKS.get(t);
        ItemStack shulker = new ItemStack(Material.valueOf(r.shulker() + "_SHULKER_BOX"));
        BlockStateMeta meta = (BlockStateMeta) shulker.getItemMeta();
        ShulkerBox box = (ShulkerBox) meta.getBlockState();
        Inventory in = box.getInventory();

        String pre = (t == 0 || t >= 4) ? "NETHERITE" : "DIAMOND";
        int prot = t == 0 ? 4 : t < 3 ? 3 : t < 9 ? 4 : t < 12 ? 5 : 6;
        int sharp = t == 0 ? 5 : 4 + t / 4;
        String c = r.color();
        String n = t == 0 ? "Смертоносца" : r.name();

        in.addItem(gear(Material.valueOf(pre + "_HELMET"), c + "Шлем " + n,
            en(Enchantment.PROTECTION, prot), en(Enchantment.UNBREAKING, 3), en(Enchantment.MENDING, 1),
            en(Enchantment.AQUA_AFFINITY, 1), en(Enchantment.RESPIRATION, 3)));
        in.addItem(gear(Material.valueOf(pre + "_CHESTPLATE"), c + "Нагрудник " + n,
            en(Enchantment.PROTECTION, prot), en(Enchantment.UNBREAKING, 3), en(Enchantment.MENDING, 1)));
        in.addItem(gear(Material.valueOf(pre + "_LEGGINGS"), c + "Поножи " + n,
            en(Enchantment.PROTECTION, prot), en(Enchantment.UNBREAKING, 3), en(Enchantment.MENDING, 1)));
        in.addItem(gear(Material.valueOf(pre + "_BOOTS"), c + "Ботинки " + n,
            en(Enchantment.PROTECTION, prot), en(Enchantment.UNBREAKING, 3), en(Enchantment.MENDING, 1),
            en(Enchantment.FEATHER_FALLING, 4), en(Enchantment.DEPTH_STRIDER, 3)));
        in.addItem(gear(Material.valueOf(pre + "_SWORD"), c + "Меч " + n,
            en(Enchantment.SHARPNESS, sharp), en(Enchantment.FIRE_ASPECT, 2), en(Enchantment.UNBREAKING, 3),
            en(Enchantment.MENDING, 1), en(Enchantment.LOOTING, 3), en(Enchantment.SWEEPING_EDGE, 3)));
        in.addItem(gear(Material.SHIELD, c + "Щит " + n, en(Enchantment.UNBREAKING, 3), en(Enchantment.MENDING, 1)));

        int totems = t == 0 ? 2 : 1 + t / 6;
        for (int i = 0; i < totems; i++) in.addItem(new ItemStack(Material.TOTEM_OF_UNDYING));
        int egap = t == 0 ? 8 : (t >= 3 ? t : 0);
        if (egap > 0) in.addItem(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, egap));
        in.addItem(new ItemStack(Material.GOLDEN_APPLE, t == 0 ? 16 : Math.min(64, 8 + 4 * t)));
        in.addItem(new ItemStack(Material.ENDER_PEARL, t == 0 ? 16 : Math.min(16, 4 + t)));

        in.addItem(rawPotion(Material.SPLASH_POTION, "§cВзрывное зелье силы", Color.RED,
            new PotionEffect(PotionEffectType.STRENGTH, 20 * 60, 1)));
        in.addItem(rawPotion(Material.SPLASH_POTION, "§dВзрывное зелье лечения", Color.FUCHSIA,
            new PotionEffect(PotionEffectType.INSTANT_HEALTH, 1, 1)));

        if (t >= 2) in.addItem(potion("sila"));
        if (t >= 4) in.addItem(potion("pobeditel"));
        if (t >= 6) in.addItem(potion("assasin"));
        if (t >= 8) in.addItem(potion("ubiystvo"));

        if (t >= 3) in.addItem(spheres.create("yarost"));
        if (t >= 4) in.addItem(spheres.create("briz"));
        if (t >= 5) in.addItem(spheres.create("granit"));
        if (t >= 6) in.addItem(spheres.create("rassvet"));
        if (t >= 8) in.addItem(spheres.create("burya"));
        if (t >= 10) in.addItem(spheres.create("ten"));
        if (t >= 12) in.addItem(spheres.create("bezdna"));

        // талисманы: два самых сильных из доступных этому киту
        int given = 0;
        for (int i = TAL_TIER.length - 1; i >= 0 && given < 2; i--) {
            if (t >= TAL_TIER[i]) {
                in.addItem(talismans.create(TAL_ORDER[i]));
                given++;
            }
        }

        meta.setBlockState(box);
        meta.setDisplayName(c + "§lKit " + (t == 0 ? "PVP" : r.name()));
        meta.setLore(List.of("§7Поставь и открой", "§8DentLord"));
        shulker.setItemMeta(meta);
        return shulker;
    }

    private record En(Enchantment e, int lvl) {}
    private En en(Enchantment e, int lvl) { return new En(e, lvl); }

    private ItemStack gear(Material m, String name, En... list) {
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.setDisplayName(name);
        it.setItemMeta(im);
        for (En x : list) it.addUnsafeEnchantment(x.e(), x.lvl());
        return it;
    }

    // ===== ЗЕЛЬЯ =====
    private ItemStack rawPotion(Material m, String name, Color color, PotionEffect... fx) {
        ItemStack it = new ItemStack(m);
        PotionMeta pm = (PotionMeta) it.getItemMeta();
        pm.setDisplayName(name);
        pm.setColor(color);
        for (PotionEffect f : fx) pm.addCustomEffect(f, true);
        it.setItemMeta(pm);
        return it;
    }

    private ItemStack potion(String id) {
        switch (id) {
            case "pobeditel":
                return rawPotion(Material.POTION, "§6§lЗелье Победителя", Color.ORANGE,
                    new PotionEffect(PotionEffectType.STRENGTH, 20 * 180, 1),
                    new PotionEffect(PotionEffectType.RESISTANCE, 20 * 180, 0),
                    new PotionEffect(PotionEffectType.REGENERATION, 20 * 30, 1));
            case "assasin":
                return rawPotion(Material.POTION, "§8§lЗелье Ассасина", Color.GRAY,
                    new PotionEffect(PotionEffectType.SPEED, 20 * 180, 2),
                    new PotionEffect(PotionEffectType.INVISIBILITY, 20 * 180, 0),
                    new PotionEffect(PotionEffectType.STRENGTH, 20 * 180, 0));
            case "ubiystvo":
                return rawPotion(Material.POTION, "§4§lЗелье Убийства", Color.MAROON,
                    new PotionEffect(PotionEffectType.STRENGTH, 20 * 90, 3),
                    new PotionEffect(PotionEffectType.SPEED, 20 * 90, 1),
                    new PotionEffect(PotionEffectType.HASTE, 20 * 90, 1));
            case "sila":
                return rawPotion(Material.POTION, "§c§lЗелье Силы", Color.RED,
                    new PotionEffect(PotionEffectType.STRENGTH, 20 * 240, 2));
            default:
                return null;
        }
    }

    // ===== СФЕРЫ =====
    private ItemStack sphere(String id) {
        for (Sphere s : SPHERES) {
            if (!s.id().equals(id)) continue;
            ItemStack it = new ItemStack(s.mat());
            ItemMeta m = it.getItemMeta();
            m.setDisplayName(s.color() + "§l" + s.name());
            m.setLore(List.of("§7" + s.desc(), "", "§eПКМ §7— использовать", "§7Перезарядка: §f" + s.cd() + " сек", "§8DentLord"));
            m.setEnchantmentGlintOverride(true);
            m.getPersistentDataContainer().set(sphereKey, PersistentDataType.STRING, id);
            it.setItemMeta(m);
            return it;
        }
        return null;
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action act = e.getAction();
        if (act != Action.RIGHT_CLICK_AIR && act != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack it = e.getItem();
        if (it == null || !it.hasItemMeta()) return;
        String id = it.getItemMeta().getPersistentDataContainer().get(sphereKey, PersistentDataType.STRING);
        if (id == null) return;
        e.setCancelled(true);

        Sphere sp = null;
        for (Sphere s : SPHERES) if (s.id().equals(id)) sp = s;
        if (sp == null) return;

        Player p = e.getPlayer();
        String key = p.getUniqueId() + ":" + id;
        long now = System.currentTimeMillis();
        Long until = sphereCd.get(key);
        if (until != null && until > now) {
            p.sendMessage("§cПерезарядка: §f" + ((until - now) / 1000 + 1) + " сек");
            return;
        }
        sphereCd.put(key, now + sp.cd() * 1000L);
        activate(p, id);
        p.sendMessage(sp.color() + sp.name() + " §7активирована!");
    }

    private void fx(Player p, PotionEffectType t, int sec, int amp) {
        p.addPotionEffect(new PotionEffect(t, sec * 20, amp));
    }

    private void activate(Player p, String id) {
        Location loc = p.getLocation();
        switch (id) {
            case "smertonosets" -> {
                fx(p, PotionEffectType.STRENGTH, 15, 2);
                fx(p, PotionEffectType.SPEED, 15, 1);
                p.playSound(loc, Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.2f);
            }
            case "death" -> {
                for (Entity en : p.getNearbyEntities(6, 6, 6)) {
                    if (en instanceof Player t && !t.equals(p) && t.getGameMode() == GameMode.SURVIVAL) {
                        t.damage(8, p);
                        t.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 100, 1));
                        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
                    }
                }
                p.getWorld().spawnParticle(Particle.SMOKE, loc.add(0, 1, 0), 80, 2, 1, 2, 0.02);
                p.playSound(loc, Sound.ENTITY_WITHER_SHOOT, 1f, 0.8f);
            }
            case "winner" -> {
                fx(p, PotionEffectType.REGENERATION, 10, 2);
                fx(p, PotionEffectType.ABSORPTION, 15, 3);
                fx(p, PotionEffectType.RESISTANCE, 10, 1);
                p.playSound(loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
            case "damage" -> {
                fx(p, PotionEffectType.STRENGTH, 10, 3);
                p.playSound(loc, Sound.ENTITY_BLAZE_SHOOT, 1f, 1f);
            }
            case "znati" -> {
                fx(p, PotionEffectType.RESISTANCE, 12, 1);
                fx(p, PotionEffectType.FIRE_RESISTANCE, 30, 0);
                p.playSound(loc, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1f);
            }
            case "destiya" -> {
                Location eye = p.getEyeLocation();
                Vector dir = eye.getDirection();
                RayTraceResult rr = p.getWorld().rayTraceBlocks(eye, dir, 12, FluidCollisionMode.NEVER, true);
                double dist = rr == null ? 12 : Math.max(0, rr.getHitPosition().distance(eye.toVector()) - 1);
                Location to = loc.clone().add(dir.clone().multiply(dist));
                p.getWorld().spawnParticle(Particle.PORTAL, loc.clone().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.1);
                p.teleport(to);
                p.getWorld().spawnParticle(Particle.PORTAL, to.clone().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.1);
                p.playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
            }
            case "asti" -> {
                fx(p, PotionEffectType.INVISIBILITY, 8, 0);
                fx(p, PotionEffectType.SPEED, 8, 2);
                p.playSound(loc, Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1f, 1f);
            }
            default -> { }
        }
    }
}
