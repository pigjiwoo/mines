package org.examdd.mine;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class MinerPlaceholder extends PlaceholderExpansion {

    private final Mine plugin;

    public MinerPlaceholder(Mine plugin) {
        this.plugin = plugin;
    }

    @Override
    @NotNull
    public String getIdentifier() {
        return "miner"; // %miner_xxx% 형태로 사용
    }

    @Override
    @NotNull
    public String getAuthor() {
        return plugin.getDescription().getAuthors().toString();
    }

    @Override
    @NotNull
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true; // 플러그인 리로드 후에도 유지
    }

    @Override
    public String onPlaceholderRequest(Player player, @NotNull String params) {
        if (player == null) {
            return "";
        }

        // PlayerMinerData를 가져오기 위해 Mine 클래스에 public 메서드 추가 필요
        // Mine.java에서 getPlayerData를 public으로 변경하거나 새 메서드 추가

        // 여기서는 리플렉션 없이 간단하게 처리
        // Mine 클래스의 getPlayerData 메서드를 public으로 변경하면 됨

        switch (params.toLowerCase()) {
            case "level":
                // %miner_level%
                return String.valueOf(plugin.getPlayerDataPublic(player).level);

            case "exp":
                // %miner_exp%
                return String.valueOf(plugin.getPlayerDataPublic(player).exp);

            case "required_exp":
                // %miner_required_exp%
                int level = plugin.getPlayerDataPublic(player).level;
                return String.valueOf(plugin.getRequiredExpPublic(level));

            case "points":
                // %miner_points%
                return String.valueOf(plugin.getPlayerDataPublic(player).points);

            case "stack":
                // %miner_stack%
                return String.valueOf(plugin.getPlayerDataPublic(player).minerStack);

            case "max_stack":
                // %miner_max_stack%
                return String.valueOf(plugin.getConfig().getInt("skills.haste_stack.max_stack"));

            case "job":
            case "class":
                // %miner_job% 또는 %miner_class%
                return "광부";

            case "exp_bar":
                // %miner_exp_bar% - 경험치 바 표시 (예: ████░░░░░░)
                return getExpBar(player);

            case "level_formatted":
                // %miner_level_formatted% - 색상 포함 레벨 표시
                return "§6Lv." + plugin.getPlayerDataPublic(player).level;

            case "stack_formatted":
                // %miner_stack_formatted% - 색상 포함 스택 표시
                int stack = plugin.getPlayerDataPublic(player).minerStack;
                int maxStack = plugin.getConfig().getInt("skills.haste_stack.max_stack");
                return "§e" + stack + "§7/§e" + maxStack;

            // 각 스킬 레벨 조회
            case "skill_ore_drop":
                return String.valueOf(plugin.getPlayerDataPublic(player).getSkillLevel("ore_drop_boost"));

            case "skill_haste_stack":
                return String.valueOf(plugin.getPlayerDataPublic(player).getSkillLevel("haste_stack"));

            case "skill_haste_duration":
                return String.valueOf(plugin.getPlayerDataPublic(player).getSkillLevel("haste_duration"));

            case "skill_pickaxe_durability":
                return String.valueOf(plugin.getPlayerDataPublic(player).getSkillLevel("pickaxe_durability"));

            default:
                return null;
        }
    }

    private String getExpBar(Player player) {
        int exp = plugin.getPlayerDataPublic(player).exp;
        int level = plugin.getPlayerDataPublic(player).level;
        int required = plugin.getRequiredExpPublic(level);

        double percentage = (double) exp / required;
        int filledBars = (int) (percentage * 10);

        StringBuilder bar = new StringBuilder("§a");
        for (int i = 0; i < 10; i++) {
            if (i < filledBars) {
                bar.append("█");
            } else {
                bar.append("§7░");
            }
        }

        return bar.toString();
    }


}