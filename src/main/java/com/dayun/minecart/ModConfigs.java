package com.dayun.minecart;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 大运重型矿车配置项（config/dayun-common.toml）。
 * Fabric 无内置配置框架，使用零依赖的轻量 TOML 读写器；支持热修改白名单并写回磁盘。
 * 所有速度单位为「格/秒」，时长单位为「秒」，内部换算由实体完成。
 */
public final class ModConfigs {
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("dayun-common.toml");
    private static final List<Option<?>> OPTIONS = new ArrayList<>();
    private static final Map<String, Option<?>> BY_KEY = new HashMap<>();

    public static final IntValue UPGRADE_IRON_COST;
    public static final IntValue UPGRADE_PISTON_COST;

    public static final DoubleValue TIER_SPEED_NORMAL;
    public static final DoubleValue TIER_SPEED_SUPER;
    public static final DoubleValue TIER_SPEED_ULTIMATE;
    public static final DoubleValue HARD_SPEED_CAP;
    public static final DoubleValue ACCELERATION;
    public static final DoubleValue BRAKE_DISTANCE;
    public static final DoubleValue DRIFT_RETENTION;
    public static final DoubleValue STEER_DAMPING;
    public static final DoubleValue STEER_RATE;
    public static final DoubleValue JUMP_VELOCITY;
    public static final DoubleValue JUMP_COOLDOWN;

    public static final IntValue NITRO_COST;
    public static final DoubleValue NITRO_DURATION;
    public static final DoubleValue NITRO_MULTIPLIER;
    public static final DoubleValue NITRO_COOLDOWN;
    public static final DoubleValue NITRO_IMPULSE;

    public static final DoubleValue IMPACT_SPEED_THRESHOLD;
    public static final DoubleValue IMPACT_DAMAGE_NORMAL;
    public static final DoubleValue IMPACT_DAMAGE_SUPER;
    public static final DoubleValue IMPACT_DAMAGE_ULTIMATE;
    public static final DoubleValue IMPACT_KNOCKBACK_H;
    public static final DoubleValue IMPACT_KNOCKBACK_V;
    public static final DoubleValue IMPACT_COOLDOWN;
    public static final BooleanValue IGNORE_ARMOR;
    public static final BooleanValue FRIENDLY_FIRE_IMMUNE;
    public static final ListValue FRIEND_WHITELIST;

    public static final IntValue COMMAND_PERMISSION_LEVEL;
    public static final DoubleValue GOTO_COOLDOWN;
    public static final DoubleValue GOTO_DURATION;
    public static final DoubleValue UP_COOLDOWN;

    public static final IntValue HUD_REFRESH_TICKS;
    public static final BooleanValue ENABLE_BOSS_BAR;
    public static final BooleanValue ENABLE_SOUNDS;

    static {
        UPGRADE_IRON_COST = intOption("acquisition", "upgradeIronCost", "升级所需铁锭数量", 4, 0, 64);
        UPGRADE_PISTON_COST = intOption("acquisition", "upgradePistonCost", "升级所需活塞数量", 1, 0, 64);

        TIER_SPEED_NORMAL = doubleOption("driving", "tierSpeedNormal", "普通档最高速度", 28.0, 4.0, 80.0);
        TIER_SPEED_SUPER = doubleOption("driving", "tierSpeedSuper", "超级档最高速度", 36.0, 4.0, 80.0);
        TIER_SPEED_ULTIMATE = doubleOption("driving", "tierSpeedUltimate", "无敌档名义最高速度（会被硬上限裁切）", 48.0, 4.0, 120.0);
        HARD_SPEED_CAP = doubleOption("driving", "hardSpeedCap", "全局防穿模速度硬上限", 40.0, 8.0, 80.0);
        ACCELERATION = doubleOption("driving", "acceleration", "加速度（格/秒²）", 14.0, 1.0, 80.0);
        BRAKE_DISTANCE = doubleOption("driving", "brakeDistance", "刹车滑行停止距离（格）", 4.0, 0.5, 30.0);
        DRIFT_RETENTION = doubleOption("driving", "driftRetention", "横向速度每 tick 保留系数（越接近 1 越漂移）", 0.88, 0.2, 0.99);
        STEER_DAMPING = doubleOption("driving", "steerDamping", "转向角速度每 tick 阻尼", 0.82, 0.3, 0.99);
        STEER_RATE = doubleOption("driving", "steerRate", "转向加速度（度/秒²）", 420.0, 60.0, 1440.0);
        JUMP_VELOCITY = doubleOption("driving", "jumpVelocity", "跳跃初速度（格/秒）", 6.5, 2.0, 20.0);
        JUMP_COOLDOWN = doubleOption("driving", "jumpCooldown", "跳跃冷却（秒）", 0.6, 0.1, 5.0);

        NITRO_COST = intOption("nitro", "nitroCost", "每次消耗红石粉数量", 8, 0, 64);
        NITRO_DURATION = doubleOption("nitro", "nitroDuration", "持续时间（秒）", 3.0, 0.5, 15.0);
        NITRO_MULTIPLIER = doubleOption("nitro", "nitroMultiplier", "最高速倍率", 1.6, 1.0, 3.0);
        NITRO_COOLDOWN = doubleOption("nitro", "nitroCooldown", "氮气结束后的冷却（秒）", 8.0, 0.0, 60.0);
        NITRO_IMPULSE = doubleOption("nitro", "nitroImpulse", "启动瞬时推力（格/秒）", 6.0, 0.0, 30.0);

        IMPACT_SPEED_THRESHOLD = doubleOption("impact", "impactSpeedThreshold", "触发冲撞伤害的最低速度（格/秒）", 18.0, 1.0, 60.0);
        IMPACT_DAMAGE_NORMAL = doubleOption("impact", "impactDamageNormal", "普通档冲撞伤害（点）", 8.0, 0.0, 100.0);
        IMPACT_DAMAGE_SUPER = doubleOption("impact", "impactDamageSuper", "超级档冲撞伤害（点）", 12.0, 0.0, 100.0);
        IMPACT_DAMAGE_ULTIMATE = doubleOption("impact", "impactDamageUltimate", "无敌档冲撞伤害（点）", 16.0, 0.0, 100.0);
        IMPACT_KNOCKBACK_H = doubleOption("impact", "impactKnockbackH", "水平击飞速度（格/秒）", 12.0, 0.0, 40.0);
        IMPACT_KNOCKBACK_V = doubleOption("impact", "impactKnockbackV", "垂直击飞速度（格/秒）", 5.0, 0.0, 30.0);
        IMPACT_COOLDOWN = doubleOption("impact", "impactCooldown", "同一目标的重复命中间隔（秒）", 0.5, 0.1, 5.0);
        IGNORE_ARMOR = boolOption("impact", "ignoreArmor", "开启后冲撞无视护甲、盾牌与保护附魔", false);
        FRIENDLY_FIRE_IMMUNE = boolOption("impact", "friendlyFireImmune", "友军免伤总开关", true);
        FRIEND_WHITELIST = listOption("impact", "friendWhitelist", "友军白名单（玩家名或 UUID）", List.of());

        COMMAND_PERMISSION_LEVEL = intOption("commands", "commandPermissionLevel", "指令所需 OP 权限等级", 2, 0, 4);
        GOTO_COOLDOWN = doubleOption("commands", "gotoCooldown", "/goto 追踪冷却（秒）", 10.0, 0.0, 120.0);
        GOTO_DURATION = doubleOption("commands", "gotoDuration", "/goto 单次追踪最长持续（秒）", 15.0, 1.0, 120.0);
        UP_COOLDOWN = doubleOption("commands", "upCooldown", "/up 与 /dayun reset 冷却（秒）", 2.0, 0.0, 60.0);

        HUD_REFRESH_TICKS = intOption("feedback", "hudRefreshTicks", "HUD 刷新间隔（tick，20tick=1秒）", 4, 1, 20);
        ENABLE_BOSS_BAR = boolOption("feedback", "enableBossBar", "氮气期间显示原版 BossBar 进度条", true);
        ENABLE_SOUNDS = boolOption("feedback", "enableSounds", "播放原版音效", true);
    }

    private ModConfigs() {}

    // ---------------- 加载与保存 ----------------

    public static void load() {
        String currentSection = "";
        if (Files.isRegularFile(CONFIG_PATH)) {
            try {
                for (String raw : Files.readAllLines(CONFIG_PATH, StandardCharsets.UTF_8)) {
                    String line = stripComment(raw).trim();
                    if (line.isEmpty()) continue;
                    if (line.startsWith("[") && line.endsWith("]")) {
                        currentSection = line.substring(1, line.length() - 1).trim();
                        continue;
                    }
                    int eq = line.indexOf('=');
                    if (eq < 0) continue;
                    String key = currentSection + "." + line.substring(0, eq).trim();
                    String value = line.substring(eq + 1).trim();
                    Option<?> option = BY_KEY.get(key);
                    if (option != null) option.parse(value);
                }
            } catch (IOException e) {
                System.err.println("[dayun] 读取配置失败: " + e.getMessage());
            }
        }
        save();
    }

    public static synchronized void save() {
        StringBuilder sb = new StringBuilder();
        sb.append("# 大运重型矿车 · Fabric 1.20.1 配置文件\n");
        sb.append("# 修改后重启游戏生效；/dayun whitelist 会即时写回本文件\n\n");
        String section = null;
        for (Option<?> option : OPTIONS) {
            if (!option.section.equals(section)) {
                section = option.section;
                sb.append("[").append(section).append("]\n");
            }
            sb.append("# ").append(option.comment).append("\n");
            sb.append(option.key).append(" = ").append(option.serialize()).append("\n\n");
        }
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Path tmp = CONFIG_PATH.resolveSibling(CONFIG_PATH.getFileName() + ".tmp");
            Files.writeString(tmp, sb.toString(), StandardCharsets.UTF_8);
            Files.move(tmp, CONFIG_PATH, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("[dayun] 写入配置失败: " + e.getMessage());
        }
    }

    private static String stripComment(String line) {
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"' && (i == 0 || line.charAt(i - 1) != '\\')) inQuotes = !inQuotes;
            if (c == '#' && !inQuotes) return line.substring(0, i);
        }
        return line;
    }

    private static <T extends Option<?>> T register(T option) {
        OPTIONS.add(option);
        BY_KEY.put(option.section + "." + option.key, option);
        return option;
    }

    private static IntValue intOption(String section, String key, String comment, int def, int min, int max) {
        return register(new IntValue(section, key, comment, def, min, max));
    }

    private static DoubleValue doubleOption(String section, String key, String comment, double def, double min, double max) {
        return register(new DoubleValue(section, key, comment, def, min, max));
    }

    private static BooleanValue boolOption(String section, String key, String comment, boolean def) {
        return register(new BooleanValue(section, key, comment, def));
    }

    private static ListValue listOption(String section, String key, String comment, List<String> def) {
        return register(new ListValue(section, key, comment, def));
    }

    // ---------------- 快捷方法 ----------------

    public static double tierSpeed(int tier) {
        return switch (tier) {
            case 1 -> TIER_SPEED_SUPER.get();
            case 2 -> TIER_SPEED_ULTIMATE.get();
            default -> TIER_SPEED_NORMAL.get();
        };
    }

    public static double impactDamage(int tier) {
        return switch (tier) {
            case 1 -> IMPACT_DAMAGE_SUPER.get();
            case 2 -> IMPACT_DAMAGE_ULTIMATE.get();
            default -> IMPACT_DAMAGE_NORMAL.get();
        };
    }

    public static String tierName(int tier) {
        return switch (tier) {
            case 1 -> "超级档";
            case 2 -> "无敌档";
            default -> "普通档";
        };
    }

    // ---------------- 配置值类型 ----------------

    private abstract static class Option<T> {
        final String section;
        final String key;
        final String comment;
        T value;

        Option(String section, String key, String comment, T def) {
            this.section = section;
            this.key = key;
            this.comment = comment;
            this.value = def;
        }

        abstract void parse(String raw);
        abstract String serialize();
    }

    public static final class IntValue extends Option<Integer> {
        private final int min, max;

        IntValue(String section, String key, String comment, int def, int min, int max) {
            super(section, key, comment, def);
            this.min = min;
            this.max = max;
        }

        @Override void parse(String raw) {
            try {
                value = Math.max(min, Math.min(max, Integer.parseInt(raw)));
            } catch (NumberFormatException ignored) {}
        }

        @Override String serialize() { return String.valueOf(value); }

        public Integer get() { return value; }
        public void set(Integer v) { value = Math.max(min, Math.min(max, v)); }
    }

    public static final class DoubleValue extends Option<Double> {
        private final double min, max;

        DoubleValue(String section, String key, String comment, double def, double min, double max) {
            super(section, key, comment, def);
            this.min = min;
            this.max = max;
        }

        @Override void parse(String raw) {
            try {
                value = Math.max(min, Math.min(max, Double.parseDouble(raw)));
            } catch (NumberFormatException ignored) {}
        }

        @Override String serialize() { return String.valueOf(value); }

        public Double get() { return value; }
        public void set(Double v) { value = Math.max(min, Math.min(max, v)); }
    }

    public static final class BooleanValue extends Option<Boolean> {
        BooleanValue(String section, String key, String comment, boolean def) {
            super(section, key, comment, def);
        }

        @Override void parse(String raw) {
            if ("true".equalsIgnoreCase(raw) || "1".equals(raw)) value = true;
            else if ("false".equalsIgnoreCase(raw) || "0".equals(raw)) value = false;
        }

        @Override String serialize() { return value ? "true" : "false"; }

        public Boolean get() { return value; }
        public void set(Boolean v) { value = v; }
    }

    public static final class ListValue extends Option<List<String>> {
        ListValue(String section, String key, String comment, List<String> def) {
            super(section, key, comment, new ArrayList<>(def));
        }

        @Override void parse(String raw) {
            String body = raw.trim();
            if (body.startsWith("[")) body = body.substring(1);
            if (body.endsWith("]")) body = body.substring(0, body.length() - 1);
            if (body.isBlank()) {
                value = new ArrayList<>();
                return;
            }
            value = Arrays.stream(body.split(","))
                    .map(String::trim)
                    .map(s -> s.replaceAll("^\"|\"$", ""))
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toCollection(ArrayList::new));
        }

        @Override String serialize() {
            return "[" + value.stream().map(s -> "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
                    .collect(Collectors.joining(", ")) + "]";
        }

        public List<String> get() { return value; }
        public void set(List<String> v) { value = new ArrayList<>(v); }
    }
}
