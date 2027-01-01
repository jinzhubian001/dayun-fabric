# 大运重型矿车 · Dayun Heavy Minecart

面向 **Minecraft 1.20.1 + Fabric** 的娱乐向重型矿车 Mod：用铁锭和活塞把普通矿车升级成可驾驶的「大运」，支持惯性漂移、氮气冲刺、三档强化、高速冲撞与自动追踪。

## 环境要求

| 项目 | 要求 |
| --- | --- |
| Minecraft | 1.20.1 |
| Fabric Loader | ≥ 0.16.10 |
| Fabric API | 0.92.6+1.20.1（或其他 1.20.1 对应版本） |
| Java | 17 及以上 |
| 安装位置 | **客户端与服务端都需要安装**（含 Fabric API） |

## 下载与安装

1. 从 [Releases](https://github.com/jinzhubian001/dayun-fabric/releases) 下载 `dayun-fabric-1.0.0.jar`，也可直接下载：[最新版 jar](https://github.com/jinzhubian001/dayun-fabric/releases/latest/download/dayun-fabric-1.0.0.jar)
2. **客户端**：安装 Fabric Loader 与 Fabric API 后，把 jar 放入 `.minecraft/mods/` 文件夹。
3. **服务端**：使用 Fabric 服务端，同样把 jar 与 Fabric API 放入 `mods/` 文件夹，启动一次后会自动生成 `config/dayun-common.toml`。
4. 进游戏手持 **铁锭 ×4 + 活塞 ×1**，右键任意原版矿车即可升级（原乘客、朝向与自定义名称会保留）。

> 本 Mod 注册了自定义实体 `dayun:heavy_minecart`，纯原版客户端连服无法正常显示和驾驶；联机时请让所有玩家在客户端安装本 Mod 与 Fabric API。

## 操作方式

| 按键 | 功能 |
| --- | --- |
| `W` | 加速 |
| `S` | 刹车（任意初速约滑行 4 格停稳） |
| `A` / `D` | 左转 / 右转（带惯性漂移） |
| `空格` | 跳跃 |
| `R` | 氮气冲刺：消耗 8 个红石粉，3 秒内极速 +60% |

屏幕下方 Action Bar 实时显示档位、当前速度、冲撞就绪状态、氮气与 `/goto` 冷却；氮气期间额外显示 BossBar 进度条，并伴随原版音效与粒子。

## 指令

所有指令需要 **OP 权限 2 级**。不乘坐矿车时，也可以准星对准 8 格内的大运矿车执行。

| 指令 | 说明 |
| --- | --- |
| `/up` | 升下一档（普通 → 超级 → 无敌） |
| `/up <0\|1\|2>` | 指定档位，需逐级升档，不能跳档 |
| `/goto <玩家>` | 锁定目标玩家并自动追踪冲撞，10 秒冷却 |
| `/goto stop` | 停止自动追踪 |
| `/dayun reset` | 退回普通档，并清空氮气、追踪与全部冷却 |
| `/dayun status` | 查看当前档位、速度、氮气与冷却 |
| `/dayun whitelist add <玩家>` | 将玩家加入友军免伤白名单（写入配置文件） |
| `/dayun whitelist remove <玩家>` | 移出白名单 |
| `/dayun whitelist list` | 查看白名单 |

## 数值一览

| 档位 | 基础极速 | 冲撞伤害 | 车顶标识 |
| --- | --- | --- | --- |
| 普通档 | 28 格/秒 | 8 点 | 铁块 |
| 超级档 | 36 格/秒 | 12 点 | 金块 |
| 无敌档 | 48 格/秒（受 40 格/秒硬上限裁切） | 16 点 | 下界合金块 |

- 冲撞触发阈值：**18 格/秒**，命中后附带水平与垂直击飞，同一目标 0.5 秒节流。
- 开启 `ignoreArmor` 后，冲撞改用数据包伤害类型 `dayun:ram_pierce`，无视护甲、盾牌、附魔与状态效果。
- 友军免伤默认开启：同车、同队、车主与白名单成员不受冲撞伤害。
- 位移按每子步 ≤0.35 格拆分，防止高速穿模。

## 配置

首次启动后在 `config/dayun-common.toml` 生成全部配置项，分组如下：

- `acquisition`：升级所需铁锭与活塞数量
- `driving`：三档速度、硬上限、加速度、刹车距离、漂移系数、转向阻尼、跳跃
- `nitro`：红石粉消耗、持续时间、倍率、冷却、瞬时推力
- `impact`：速度阈值、三档伤害、击飞、冷却、无视护甲、友军免伤与白名单
- `commands`：OP 权限等级、`/goto` 与 `/up` 冷却
- `feedback`：HUD 刷新频率、BossBar 与音效开关

除 `/dayun whitelist` 会即时写回白名单外，其他数值修改后重启游戏生效。

## 从源码构建

需要 JDK 17，工程使用 Fabric Loom 与官方 Mojang 映射：

```bash
./gradlew build
```

产物位于 `build/libs/dayun-fabric-1.0.0.jar`。开发调试可运行 `./gradlew runClient` 或 `./gradlew runServer`（首次运行需先同意 `run/eula.txt`）。

## 许可

All Rights Reserved，详见 `fabric.mod.json`。欢迎自行修改与二次开发。
