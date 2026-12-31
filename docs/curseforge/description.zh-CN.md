# 能量护盾

右键佩戴能量护盾，或将它放入 Curios 饰品栏。护盾会弹开箭矢和火球，吸收大部分伤害，包括魔法、饥饿、溺水和虚空伤害。

停止受击后，护盾会自动恢复。通过原版附魔，你可以提高护盾上限、加快恢复，或选择六种特化形态之一。

| 待机 | 受击反弹 | 护盾破碎 |
| :---: | :---: | :---: |
| ![蓝金色护盾环绕玩家](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/idle.gif) | ![箭矢击中护盾，受击处亮起](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/arrow-hit.gif) | ![护盾耗尽后碎片向外散开](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/break.gif) |
| **自动恢复** | **游泳** | **鞘翅滑翔** |
| ![金色波纹扫过正在恢复的护盾](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/recharge.gif) | ![护盾随游泳姿态转动](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/swim.gif) | ![护盾贴合滑翔中的玩家](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/elytra.gif) |

## 常规附魔

| 附魔 | 默认效果 |
| --- | --- |
| 保护 | 吸收伤害时，每级少消耗 5% 护盾。 |
| 火焰保护、爆炸保护、摔落缓冲 | 受到对应类型的伤害时，每级少消耗 10% 护盾。 |
| 弹射物保护 | 吸收弹射物伤害或反弹弹射物时，每级少消耗 10% 护盾。 |
| 耐久 | 护盾上限 = 基础上限 ^ (1 + 0.1 × 等级)。默认上限为 100 点，耐久 III 显示为 399 点。 |
| 效率 | 每级增加 10% 的护盾恢复量。 |
| 荆棘 | 受到近战攻击时，每级反弹已吸收伤害的 15%。 |
| 无限 | **护盾值高于当前生命值**时，可挡下致命伤害，包括 `/kill`。消耗与当前生命值等量的护盾，保留原有生命值。 |
| 绑定诅咒 | 佩戴后无法主动取下。 |

保护类附魔沿用原版互斥规则。通过指令等方式叠加时，适用的减耗效果相加。超过 100% 的部分会转为护盾恢复量。

## 特化附魔

六种特化附魔互斥，均可与常规附魔搭配。

在 Forge 1.20.1 中，风暴护盾改用**力量**附魔，最高 III 级。

| 冲击护盾 · 冲击 | 洋流护盾 · 激流 |
| :---: | :---: |
| ![冲刺撞伤尸壳](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/impact.gif) | ![在雨中借激流升空](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/tide.gif) |
| 双击移动键冲刺，撞伤沿途的敌人。滑翔时可为鞘翅加速。 | 游泳时持续向前推进。淋雨时双击移动键可腾空冲刺，也能为鞘翅加速。 |
| **风暴护盾 · 风爆** | **雷电护盾 · 引雷** |
| ![连续踩踏敌人并弹起](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/storm.gif) | ![闪电在怪群中连锁爆发](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/lightning.gif) |
| 每级多一次空中跳跃。下落超过 1.5 格后踩中敌人，弹起并补满跳跃次数。 | 雷击攻击者。蓄满电后释放雷击光环，闪电会在敌人之间传导。 |
| **冰霜护盾 · 冰霜行者** | **火焰护盾 · 火焰附加** |
| ![近战攻击者被封入冰块](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/frost.gif) | ![火环向四周扩散](https://raw.githubusercontent.com/revoltl/energy-shield/main/docs/images/flame.gif) |
| 踏水结冰。近战攻击者会积攒寒意，寒意叠满后被冰封。 | 点燃近战攻击者。热量蓄满时释放火环，灼烧周围的敌人。 |

指令叠加多种特化时，按以下顺序取第一种。**冲击 → 洋流 → 火焰 → 风暴 → 雷电 → 冰霜**

---

- Minecraft 1.21.1 · NeoForge 21.1+ · Curios API 9.5.1–9.x
- Minecraft 1.20.1 · Forge 47.4.30+ · Curios API 5.14.1–5.x

客户端和服务端均需安装本模组及 Curios API。

[问题反馈](https://github.com/revoltl/energy-shield/issues)
