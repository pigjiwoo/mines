package org.examdd.mine;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class Mine extends JavaPlugin implements Listener {

    private static Mine instance;
    private File playerDataFile;
    private FileConfiguration playerData;
    private Map<UUID, PlayerMinerData> playerCache = new HashMap<>();
    private Map<UUID, BossBar> playerBossBars = new HashMap<>();
    private Map<UUID, Integer> bossBarHideTasks = new HashMap<>();
    private Map<UUID, Integer> actionBarTasks = new HashMap<>();

    @Override
    public void onEnable() {
        instance = this;

        saveDefaultConfig();
        setupDefaultConfig();

        setupPlayerData();

        getServer().getPluginManager().registerEvents(this, this);

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new MinerPlaceholder(this).register();
            getLogger().info("§a[광부 스킬] PlaceholderAPI 연동 완료!");
        } else {
            getLogger().warning("§e[광부 스킬] PlaceholderAPI를 찾을 수 없습니다. 플레이스홀더 기능이 비활성화됩니다.");
        }


        Bukkit.getScheduler().runTaskTimer(this, this::saveAllPlayerData, 6000L, 6000L);

        getLogger().info("§a[광부 스킬] 플러그인이 활성화되었습니다!");
    }

    @Override
    public void onDisable() {
        Bukkit.getScheduler().cancelTasks(this);
        bossBarHideTasks.clear();


        for (BossBar bossBar : playerBossBars.values()) {
            bossBar.removeAll();
        }
        playerBossBars.clear();

        getLogger().info("§e[광부 스킬] 플레이어 데이터 저장 중...");
        saveAllPlayerData();
        getLogger().info("§a[광부 스킬] 플레이어 데이터 저장 완료!");
        getLogger().info("§c[광부 스킬] 플러그인이 비활성화되었습니다!");
    }

    private void setupDefaultConfig() {
        FileConfiguration config = getConfig();

        // 경험치 설정
        config.addDefault("exp.deepslate", 1);
        config.addDefault("exp.stone", 1);
        config.addDefault("exp.coal_ore", 2);
        config.addDefault("exp.deepslate_coal_ore", 2);
        config.addDefault("exp.iron_ore", 2);
        config.addDefault("exp.deepslate_iron_ore", 2);
        config.addDefault("exp.copper_ore", 2);
        config.addDefault("exp.deepslate_copper_ore", 2);
        config.addDefault("exp.gold_ore", 3);
        config.addDefault("exp.deepslate_gold_ore", 3);
        config.addDefault("exp.redstone_ore", 2);
        config.addDefault("exp.deepslate_redstone_ore", 2);
        config.addDefault("exp.lapis_ore", 2);
        config.addDefault("exp.deepslate_lapis_ore", 2);
        config.addDefault("exp.diamond_ore", 3);
        config.addDefault("exp.deepslate_diamond_ore", 3);
        config.addDefault("exp.emerald_ore", 3);
        config.addDefault("exp.deepslate_emerald_ore", 3);
        config.addDefault("exp.nether_quartz_ore", 2);
        config.addDefault("exp.nether_gold_ore", 2);
        config.addDefault("exp.ancient_debris", 5);


        config.addDefault("level_up.base_exp", 100);
        config.addDefault("level_up.exp_multiplier", 1.5);
        config.addDefault("level_up.points_per_level", 1);


        config.addDefault("skills.ore_drop_boost.max_level", 5);
        config.addDefault("skills.ore_drop_boost.chance_per_level", 5);

        config.addDefault("skills.haste_stack.max_level", 5);
        config.addDefault("skills.haste_stack.enabled", true);
        config.addDefault("skills.haste_stack.max_stack", 99);
        config.addDefault("skills.haste_stack.stack_reduce_per_level", 1);

        config.addDefault("skills.haste_duration.max_level", 5);
        config.addDefault("skills.haste_duration.duration_per_level", 1);
        config.addDefault("skills.haste_duration.base_duration", 5);
        config.addDefault("skills.haste_duration.unlock_level", 5);

        config.addDefault("skills.haste_active.base_duration", 5);
        config.addDefault("skills.haste_active.haste_level", 4);

        config.addDefault("skills.pickaxe_durability.max_level", 5);
        config.addDefault("skills.pickaxe_durability.reduce_per_level", 10);

        config.options().copyDefaults(true);
        saveConfig();
    }

    private void setupPlayerData() {
        playerDataFile = new File(getDataFolder(), "playerdata.yml");
        if (!playerDataFile.exists()) {
            try {
                playerDataFile.createNewFile();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        playerData = YamlConfiguration.loadConfiguration(playerDataFile);
    }

    private void savePlayerData() {
        try {
            playerData.save(playerDataFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        if (!player.hasPermission("mine.skill")) {
            return;
        }

        loadPlayerData(player);

        Bukkit.getScheduler().runTaskLater(this, () -> createBossBar(player), 2L);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();


        if (bossBarHideTasks.containsKey(uuid)) {
            Bukkit.getScheduler().cancelTask(bossBarHideTasks.get(uuid));
            bossBarHideTasks.remove(uuid);
        }

        if (actionBarTasks.containsKey(uuid)) {
            Bukkit.getScheduler().cancelTask(actionBarTasks.get(uuid));
            actionBarTasks.remove(uuid);
        }

        if (playerBossBars.containsKey(uuid)) {
            playerBossBars.get(uuid).removeAll();
            playerBossBars.remove(uuid);
        }

        if (playerCache.containsKey(uuid)) {
            PlayerMinerData data = playerCache.get(uuid);
            savePlayerData(player, data);
            getLogger().info("§a플레이어 " + player.getName() + " 데이터 저장 완료 (레벨: " + data.level + ", 스택: " + data.minerStack + ")");
            playerCache.remove(uuid);
        }
    }

    private void createBossBar(Player player) {

        UUID uuid = player.getUniqueId();
        if (playerBossBars.containsKey(uuid)) {
            playerBossBars.get(uuid).removeAll();
        }

        BossBar bossBar = Bukkit.createBossBar(
                "§6⛏ 광부 레벨 1 §7| §e0/100 EXP",
                BarColor.YELLOW,
                BarStyle.SEGMENTED_10
        );
        bossBar.setVisible(false);
        bossBar.addPlayer(player);
        playerBossBars.put(uuid, bossBar);


        Bukkit.getScheduler().runTaskLater(this, () -> updateBossBar(player), 1L);
    }

    private void updateBossBar(Player player) {
        BossBar bossBar = playerBossBars.get(player.getUniqueId());
        if (bossBar == null) return;

        PlayerMinerData data = getPlayerData(player);
        int requiredExp = getRequiredExp(data.level);
        double progress = Math.min(1.0, Math.max(0.0, (double) data.exp / requiredExp));

        bossBar.setTitle("§6⛏ 광부 레벨 " + data.level + " §7| §e" + data.exp + "/" + requiredExp + " EXP");
        bossBar.setProgress(progress);
    }

    private void showBossBarTemporarily(Player player) {
        UUID uuid = player.getUniqueId();
        BossBar bossBar = playerBossBars.get(uuid);
        if (bossBar == null) return;


        updateBossBar(player);
        bossBar.setVisible(true);

        if (bossBarHideTasks.containsKey(uuid)) {
            Bukkit.getScheduler().cancelTask(bossBarHideTasks.get(uuid));
        }


        int taskId = Bukkit.getScheduler().runTaskLater(this, () -> {
            bossBar.setVisible(false);
            bossBarHideTasks.remove(uuid);
        }, 20L).getTaskId();

        bossBarHideTasks.put(uuid, taskId);
    }

    private void showActionBar(Player player, String message) {
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(message));
    }

    private void showActionBarPersistent(Player player, String message, int ticks) {
        UUID uuid = player.getUniqueId();


        if (actionBarTasks.containsKey(uuid)) {
            Bukkit.getScheduler().cancelTask(actionBarTasks.get(uuid));
        }

        showActionBar(player, message);

        int taskId = Bukkit.getScheduler().runTaskTimer(this, new Runnable() {
            int remainingTicks = ticks;

            @Override
            public void run() {
                if (remainingTicks <= 0 || !player.isOnline()) {
                    if (actionBarTasks.containsKey(uuid)) {
                        Bukkit.getScheduler().cancelTask(actionBarTasks.get(uuid));
                        actionBarTasks.remove(uuid);
                    }
                    return;
                }

                showActionBar(player, message);
                remainingTicks -= 5;
            }
        }, 5L, 5L).getTaskId();

        actionBarTasks.put(uuid, taskId);
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();


        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        if (!isPickaxe(item.getType())) {
            return;
        }

        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) {
            return;
        }


        if (!player.hasPermission("mine.skill")) {
            return;
        }

        PlayerMinerData data = getPlayerData(player);


        int hasteStackLevel = data.getSkillLevel("haste_stack");
        if (hasteStackLevel <= 0) {
            player.sendMessage("§c광부 스택 스킬을 먼저 찍어주세요!");
            event.setCancelled(true);
            return;
        }

        if (data.level < getConfig().getInt("skills.haste_duration.unlock_level")) {
            player.sendMessage("§c성급함 스킬은 레벨 " + getConfig().getInt("skills.haste_duration.unlock_level") + " 이상부터 사용 가능합니다!");
            event.setCancelled(true);
            return;
        }

        int maxStackConfig = getConfig().getInt("skills.haste_stack.max_stack");
        int stackReducePerLevel = getConfig().getInt("skills.haste_stack.stack_reduce_per_level");
        int requiredStack = maxStackConfig - (hasteStackLevel * stackReducePerLevel);


        if (requiredStack < 1) {
            requiredStack = 1;
        }

        // 스택 확인
        if (data.minerStack < requiredStack) {
            player.sendMessage("§c광부 스택이 부족합니다! §7(§e" + data.minerStack + "§7/§e" + requiredStack + "§7)");
            event.setCancelled(true);
            return;
        }


        data.minerStack -= requiredStack;

        // 성급함 부여
        int baseDuration = getConfig().getInt("skills.haste_active.base_duration");
        int durationLevel = data.getSkillLevel("haste_duration");
        int durationPerLevel = getConfig().getInt("skills.haste_duration.duration_per_level");
        int duration = baseDuration + (durationLevel * durationPerLevel);

        int hasteLevel = getConfig().getInt("skills.haste_active.haste_level");

        player.addPotionEffect(new PotionEffect(
                PotionEffectType.HASTE,
                duration * 20,
                hasteLevel
        ));

        player.sendMessage("§a⚡ 성급함 " + (hasteLevel + 1) + " §a효과가 부여되었습니다! §7(§e" + duration + "초§7)");
        player.sendMessage("§7광부 스택 §e" + requiredStack + " §7소모 §8→ §e" + data.minerStack + " §7남음");
        player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 2.0f);

        //스택액션바
        showActionBarPersistent(player, "§6⛏ 광부 스택: §e" + data.minerStack + "§7/§e" + maxStackConfig, 100);

        savePlayerData(player, data);
        event.setCancelled(true);
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Material blockType = event.getBlock().getType();

        ItemStack item = player.getInventory().getItemInMainHand();
        if (!isPickaxe(item.getType())) {
            return;
        }


        if (!player.hasPermission("mine.skill")) {
            return;
        }


        int exp = getExpForBlock(blockType);
        if (exp > 0) {
            addExp(player, exp);
        }

        PlayerMinerData data = getPlayerData(player);


        int maxStack = getConfig().getInt("skills.haste_stack.max_stack");
        boolean stackChanged = false;

        if (data.minerStack < maxStack) {
            data.minerStack++;
            stackChanged = true;
        }


        if (stackChanged || data.minerStack == maxStack) {
            showActionBarPersistent(player, "§6⛏ 광부 스택: §e" + data.minerStack + "§7/§e" + maxStack, 40);
        }

        //광물 드랍 증가 스킬
        if (isOre(blockType)) {
            int dropBoostLevel = data.getSkillLevel("ore_drop_boost");
            if (dropBoostLevel > 0) {
                int chance = getConfig().getInt("skills.ore_drop_boost.chance_per_level") * dropBoostLevel;
                if (new Random().nextInt(100) < chance) {
                    event.getBlock().getWorld().dropItemNaturally(
                            event.getBlock().getLocation(),
                            new ItemStack(blockType, 1)
                    );
                }
            }
        }

        // 곡괭이 내구도 감소 방지
        int durabilityLevel = data.getSkillLevel("pickaxe_durability");
        if (durabilityLevel > 0) {
            int chance = durabilityLevel * getConfig().getInt("skills.pickaxe_durability.reduce_per_level");
            if (new Random().nextInt(100) < chance) {
                ItemStack pickaxe = item.clone();
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    if (item.getType() == pickaxe.getType()) {
                        item.setDurability((short)(item.getDurability() - 1));
                    }
                }, 1L);
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("광부스킬") || command.getName().equalsIgnoreCase("스킬")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("§c플레이어만 사용 가능합니다.");
                return true;
            }
            Player player = (Player) sender;
            openSkillGUI(player);
            return true;
        }

        if (command.getName().equalsIgnoreCase("광부관리")) {

            if (!sender.isOp() && !sender.hasPermission("mine.admin")) {
                sender.sendMessage("§c이 명령어를 사용할 권한이 없습니다!");
                return true;
            }

            if (args.length == 0) {
                sender.sendMessage("§c§l[광부 관리 명령어]");
                sender.sendMessage("§e/광부관리 레벨설정 <플레이어> <레벨> §7- 플레이어 레벨 설정");
                sender.sendMessage("§e/광부관리 경험치추가 <플레이어> <경험치> §7- 플레이어 경험치 추가");
                sender.sendMessage("§e/광부관리 초기화 <플레이어> §7- 플레이어 스킬 포인트 초기화");
                sender.sendMessage("§e/광부관리 정보 <플레이어> §7- 플레이어 정보 확인");
                return true;
            }

            String subCommand = args[0].toLowerCase();

            switch (subCommand) {
                case "레벨설정":
                    if (args.length < 3) {
                        sender.sendMessage("§c사용법: /광부관리 레벨설정 <플레이어> <레벨>");
                        return true;
                    }
                    handleSetLevel(sender, args[1], args[2]);
                    break;

                case "경험치추가":
                    if (args.length < 3) {
                        sender.sendMessage("§c사용법: /광부관리 경험치추가 <플레이어> <경험치>");
                        return true;
                    }
                    handleAddExp(sender, args[1], args[2]);
                    break;

                case "초기화":
                    if (args.length < 2) {
                        sender.sendMessage("§c사용법: /광부관리 초기화 <플레이어>");
                        return true;
                    }
                    handleResetSkills(sender, args[1]);
                    break;

                case "정보":
                    if (args.length < 2) {
                        sender.sendMessage("§c사용법: /광부관리 정보 <플레이어>");
                        return true;
                    }
                    handlePlayerInfo(sender, args[1]);
                    break;

                default:
                    sender.sendMessage("§c알 수 없는 명령어입니다. /광부관리 로 도움말을 확인하세요.");
                    break;
            }
            return true;
        }

        return false;
    }
    private void handleSetLevel(CommandSender sender, String playerName, String levelStr) {
        Player target = Bukkit.getPlayer(playerName);
        if (target == null) {
            sender.sendMessage("§c플레이어를 찾을 수 없습니다: " + playerName);
            return;
        }

        try {
            int newLevel = Integer.parseInt(levelStr);
            if (newLevel < 1) {
                sender.sendMessage("§c레벨은 1 이상이어야 합니다!");
                return;
            }

            PlayerMinerData data = getPlayerData(target);
            int oldLevel = data.level;
            data.level = newLevel;
            data.exp = 0;
            savePlayerData(target, data);

            sender.sendMessage("§a" + target.getName() + "의 레벨을 " + oldLevel + " → " + newLevel + "로 설정했습니다.");
            target.sendMessage("§a관리자가 당신의 광부 레벨을 " + newLevel + "로 설정했습니다!");
            updateBossBar(target);
        } catch (NumberFormatException e) {
            sender.sendMessage("§c올바른 숫자를 입력하세요!");
        }
    }

    private void handleAddExp(CommandSender sender, String playerName, String expStr) {
        Player target = Bukkit.getPlayer(playerName);
        if (target == null) {
            sender.sendMessage("§c플레이어를 찾을 수 없습니다: " + playerName);
            return;
        }

        try {
            int expToAdd = Integer.parseInt(expStr);
            if (expToAdd < 1) {
                sender.sendMessage("§c경험치는 1 이상이어야 합니다!");
                return;
            }

            addExp(target, expToAdd);
            sender.sendMessage("§a" + target.getName() + "에게 경험치 " + expToAdd + "를 지급했습니다.");
            target.sendMessage("§a관리자가 당신에게 경험치 §e" + expToAdd + "§a를 지급했습니다!");
        } catch (NumberFormatException e) {
            sender.sendMessage("§c올바른 숫자를 입력하세요!");
        }
    }

    private void handleResetSkills(CommandSender sender, String playerName) {
        Player target = Bukkit.getPlayer(playerName);
        if (target == null) {
            sender.sendMessage("§c플레이어를 찾을 수 없습니다: " + playerName);
            return;
        }

        PlayerMinerData data = getPlayerData(target);


        int totalPoints = (data.level - 1) * getConfig().getInt("level_up.points_per_level");

        for (String skillKey : data.skills.keySet()) {
            data.skills.put(skillKey, 0);
        }

        data.points = totalPoints;
        data.minerStack = 0;

        savePlayerData(target, data);

        sender.sendMessage("§a" + target.getName() + "의 스킬을 초기화했습니다. (포인트: " + totalPoints + ")");
        target.sendMessage("§e관리자가 당신의 스킬을 초기화했습니다!");
        target.sendMessage("§7사용 가능한 스킬 포인트: §e" + totalPoints);
        target.playSound(target.getLocation(), org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
    }

    private void handlePlayerInfo(CommandSender sender, String playerName) {
        Player target = Bukkit.getPlayer(playerName);
        if (target == null) {
            sender.sendMessage("§c플레이어를 찾을 수 없습니다: " + playerName);
            return;
        }

        PlayerMinerData data = getPlayerData(target);
        int requiredExp = getRequiredExp(data.level);

        sender.sendMessage("§6§l========== " + target.getName() + " 정보 ==========");
        sender.sendMessage("§e레벨: §f" + data.level);
        sender.sendMessage("§e경험치: §f" + data.exp + " / " + requiredExp);
        sender.sendMessage("§e스킬 포인트: §f" + data.points);
        sender.sendMessage("§e광부 스택: §f" + data.minerStack + " / " + getConfig().getInt("skills.haste_stack.max_stack"));
        sender.sendMessage("§6§l스킬 레벨:");
        sender.sendMessage("  §b광물 획득 확률 증가: §f" + data.getSkillLevel("ore_drop_boost") + " / " + getConfig().getInt("skills.ore_drop_boost.max_level"));
        sender.sendMessage("  §b광부 스택: §f" + data.getSkillLevel("haste_stack") + " / " + getConfig().getInt("skills.haste_stack.max_level"));
        sender.sendMessage("  §b성급함 지속시간: §f" + data.getSkillLevel("haste_duration") + " / " + getConfig().getInt("skills.haste_duration.max_level"));
        sender.sendMessage("  §b곡괭이 내구도: §f" + data.getSkillLevel("pickaxe_durability") + " / " + getConfig().getInt("skills.pickaxe_durability.max_level"));
        sender.sendMessage("§6§l=====================================");
    }

    private void openSkillGUI(Player player) {
        PlayerMinerData data = getPlayerData(player);

        Inventory inv = Bukkit.createInventory(null, 27, "§6⛏ 광부 스킬트리");

        ItemStack levelInfo = new ItemStack(Material.EXPERIENCE_BOTTLE);
        ItemMeta levelMeta = levelInfo.getItemMeta();
        levelMeta.setDisplayName("§a레벨 정보");
        int requiredExp = getRequiredExp(data.level);
        levelMeta.setLore(Arrays.asList(
                "§7현재 레벨: §e" + data.level,
                "§7경험치: §e" + data.exp + "§7/§e" + requiredExp,
                "§7스킬 포인트: §e" + data.points,
                "§7광부 스택: §e" + data.minerStack + "§7/§e" + getConfig().getInt("skills.haste_stack.max_stack")
        ));
        levelInfo.setItemMeta(levelMeta);
        inv.setItem(4, levelInfo);

        inv.setItem(10, createSkillItem(
                Material.DIAMOND,
                "ore_drop_boost",
                "§b광물 획득 확률 증가",
                "광석을 캘 때 추가 드랍 확률 증가",
                data.getSkillLevel("ore_drop_boost"),
                getConfig().getInt("skills.ore_drop_boost.max_level"),
                data.points
        ));

        // 광부 스택
        List<String> stackLore = new ArrayList<>();
        stackLore.add("§7블록 채굴 시 광부 스택 적립");
        stackLore.add("§7스택 소모로 성급함 발동");
        stackLore.add("§7필요 스택 감소 효과");
        if (data.level < getConfig().getInt("skills.haste_duration.unlock_level")) {
            stackLore.add("§c레벨 " + getConfig().getInt("skills.haste_duration.unlock_level") + " 이상 필요!");
        }

        inv.setItem(12, createSkillItemWithLore(
                Material.NETHER_STAR,
                "haste_stack",
                "§b광부 스택",
                stackLore,
                data.getSkillLevel("haste_stack"),
                getConfig().getInt("skills.haste_stack.max_level"),
                data.points,
                data.level >= getConfig().getInt("skills.haste_duration.unlock_level")
        ));

        //성급함 지속시간
        List<String> hasteLore = new ArrayList<>();
        hasteLore.add("§7성급함 지속시간 증가");
        if (data.level < getConfig().getInt("skills.haste_duration.unlock_level")) {
            hasteLore.add("§c레벨 " + getConfig().getInt("skills.haste_duration.unlock_level") + " 이상 필요!");
        }

        inv.setItem(14, createSkillItemWithLore(
                Material.SUGAR,
                "haste_duration",
                "§b성급함 지속시간 증가",
                hasteLore,
                data.getSkillLevel("haste_duration"),
                getConfig().getInt("skills.haste_duration.max_level"),
                data.points,
                data.level >= getConfig().getInt("skills.haste_duration.unlock_level")
        ));

        //곡괭이 내구도
        inv.setItem(16, createSkillItem(
                Material.ANVIL,
                "pickaxe_durability",
                "§b곡괭이 내구도 보호",
                "곡괭이 내구도 소모 확률 감소",
                data.getSkillLevel("pickaxe_durability"),
                getConfig().getInt("skills.pickaxe_durability.max_level"),
                data.points
        ));

        player.openInventory(inv);
    }

    private ItemStack createSkillItem(Material material, String skillKey, String name, String description, int currentLevel, int maxLevel, int availablePoints) {
        return createSkillItemWithLore(material, skillKey, name, Arrays.asList("§7" + description), currentLevel, maxLevel, availablePoints, true);
    }

    private ItemStack createSkillItemWithLore(Material material, String skillKey, String name, List<String> customLore, int currentLevel, int maxLevel, int availablePoints, boolean unlocked) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(name);
        List<String> lore = new ArrayList<>(customLore);
        lore.add("");
        lore.add("§7현재 레벨: §e" + currentLevel + "§7/§e" + maxLevel);

        if (!unlocked) {
            lore.add("§c잠금 상태!");
        } else if (currentLevel < maxLevel) {
            if (availablePoints > 0) {
                lore.add("§a클릭하여 업그레이드!");
                meta.addEnchant(Enchantment.FORTUNE, 1, true);
                meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
            } else {
                lore.add("§c스킬 포인트가 부족합니다!");
            }
        } else {
            lore.add("§6최대 레벨 달성!");
        }

        meta.setLore(lore);
        item.setItemMeta(meta);

        return item;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;

        if (event.getView().getTitle().equals("§6⛏ 광부 스킬트리")) {
            event.setCancelled(true);

            Player player = (Player) event.getWhoClicked();
            ItemStack clicked = event.getCurrentItem();

            if (clicked == null || !clicked.hasItemMeta()) return;

            PlayerMinerData data = getPlayerData(player);

            String skillKey = null;
            int maxLevel = 0;
            boolean unlocked = true;

            switch (event.getSlot()) {
                case 10:
                    skillKey = "ore_drop_boost";
                    maxLevel = getConfig().getInt("skills.ore_drop_boost.max_level");
                    break;
                case 12:
                    skillKey = "haste_stack";
                    maxLevel = getConfig().getInt("skills.haste_stack.max_level");
                    unlocked = data.level >= getConfig().getInt("skills.haste_duration.unlock_level");
                    break;
                case 14:
                    skillKey = "haste_duration";
                    maxLevel = getConfig().getInt("skills.haste_duration.max_level");
                    unlocked = data.level >= getConfig().getInt("skills.haste_duration.unlock_level");
                    break;
                case 16:
                    skillKey = "pickaxe_durability";
                    maxLevel = getConfig().getInt("skills.pickaxe_durability.max_level");
                    break;
            }

            if (skillKey != null) {
                if (!unlocked) {
                    player.sendMessage("§c이 스킬은 레벨 " + getConfig().getInt("skills.haste_duration.unlock_level") + " 이상부터 해금됩니다!");
                    player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                    return;
                }

                int currentLevel = data.getSkillLevel(skillKey);

                if (currentLevel < maxLevel && data.points > 0) {
                    data.upgradeSkill(skillKey);
                    data.points--;
                    player.sendMessage("§a스킬이 업그레이드되었습니다! §7(" + skillKey + " → " + (currentLevel + 1) + ")");
                    player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
                    savePlayerData(player, data);


                    player.closeInventory();
                    Bukkit.getScheduler().runTaskLater(this, () -> openSkillGUI(player), 1L);
                } else if (currentLevel >= maxLevel) {
                    player.sendMessage("§c이미 최대 레벨입니다!");
                    player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                } else {
                    player.sendMessage("§c스킬 포인트가 부족합니다!");
                    player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                }
            }
        }
    }

    private boolean isPickaxe(Material material) {
        return material == Material.WOODEN_PICKAXE ||
                material == Material.STONE_PICKAXE ||
                material == Material.IRON_PICKAXE ||
                material == Material.GOLDEN_PICKAXE ||
                material == Material.DIAMOND_PICKAXE ||
                material == Material.NETHERITE_PICKAXE;
    }

    private boolean isOre(Material material) {
        String name = material.name();
        return name.contains("_ORE") || name.equals("ANCIENT_DEBRIS");
    }

    private int getExpForBlock(Material material) {
        String configKey = "exp." + material.name().toLowerCase();
        return getConfig().getInt(configKey, 0);
    }

    private int getRequiredExp(int level) {
        double baseExp = getConfig().getDouble("level_up.base_exp");
        double multiplier = getConfig().getDouble("level_up.exp_multiplier");
        return (int) (baseExp * Math.pow(multiplier, level - 1));
    }

    private void addExp(Player player, int exp) {
        PlayerMinerData data = getPlayerData(player);
        data.exp += exp;

        int requiredExp = getRequiredExp(data.level);

        if (data.exp >= requiredExp) {
            data.exp -= requiredExp;
            data.level++;
            data.points += getConfig().getInt("level_up.points_per_level");

            player.sendTitle("§6§l레벨 업!", "§eLevel " + data.level + " | 스킬 포인트 +" + getConfig().getInt("level_up.points_per_level"), 10, 40, 10);
            player.playSound(player.getLocation(), org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        }

        // 보스바
        showBossBarTemporarily(player);
        savePlayerData(player, data);
    }

    private PlayerMinerData getPlayerData(Player player) {
        return playerCache.computeIfAbsent(player.getUniqueId(), uuid -> loadPlayerDataFromFile(player));
    }

    private void loadPlayerData(Player player) {
        playerCache.put(player.getUniqueId(), loadPlayerDataFromFile(player));
    }

    private PlayerMinerData loadPlayerDataFromFile(Player player) {
        String path = "players." + player.getUniqueId().toString();

        if (!playerData.contains(path)) {
            return new PlayerMinerData();
        }

        PlayerMinerData data = new PlayerMinerData();
        data.level = playerData.getInt(path + ".level", 1);
        data.exp = playerData.getInt(path + ".exp", 0);
        data.points = playerData.getInt(path + ".points", 0);
        data.minerStack = playerData.getInt(path + ".minerStack", 0);
        data.lastHasteUse = playerData.getLong(path + ".lastHasteUse", 0);

        for (String skillKey : Arrays.asList("ore_drop_boost", "haste_stack", "haste_duration", "pickaxe_durability")) {
            data.setSkillLevel(skillKey, playerData.getInt(path + ".skills." + skillKey, 0));
        }

        return data;
    }

    private void savePlayerData(Player player, PlayerMinerData data) {
        String path = "players." + player.getUniqueId().toString();

        playerData.set(path + ".level", data.level);
        playerData.set(path + ".exp", data.exp);
        playerData.set(path + ".points", data.points);
        playerData.set(path + ".minerStack", data.minerStack);
        playerData.set(path + ".lastHasteUse", data.lastHasteUse);

        for (Map.Entry<String, Integer> entry : data.skills.entrySet()) {
            playerData.set(path + ".skills." + entry.getKey(), entry.getValue());
        }

        savePlayerData();
    }

    private void saveAllPlayerData() {
        int savedCount = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            if (playerCache.containsKey(uuid)) {
                savePlayerData(player, playerCache.get(uuid));
                savedCount++;
            }
        }
        if (savedCount > 0) {
            getLogger().info("§a자동 저장: " + savedCount + "명의 플레이어 데이터 저장 완료");
        }
    }

    public static Mine getInstance() {
        return instance;
    }

    public PlayerMinerData getPlayerDataPublic(Player player) {
        return getPlayerData(player);
    }

    public int getRequiredExpPublic(int level) {
        return getRequiredExp(level);
    }

    // 내부 플레이어 데이터 클래스
    public static class PlayerMinerData {
        public int level = 1;
        public int exp = 0;
        public int points = 0;
        public int minerStack = 0;
        public long lastHasteUse = 0;
        public Map<String, Integer> skills = new HashMap<>();

        public PlayerMinerData() {
            skills.put("ore_drop_boost", 0);
            skills.put("haste_stack", 0);
            skills.put("haste_duration", 0);
            skills.put("pickaxe_durability", 0);
        }

        public int getSkillLevel(String skillKey) {
            return skills.getOrDefault(skillKey, 0);
        }

        public void setSkillLevel(String skillKey, int level) {
            skills.put(skillKey, level);
        }

        public void upgradeSkill(String skillKey) {
            skills.put(skillKey, skills.getOrDefault(skillKey, 0) + 1);
        }
    }
}