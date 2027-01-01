# 能量护盾

[English](README.md)

右键佩戴能量护盾，或将它放入 Curios 饰品栏。护盾能弹开箭矢和火球，吸收包括魔法、饥饿、溺水和虚空在内的大部分伤害。停止受击后，护盾会自动恢复。

可选择始终显示、受击时显示或始终隐藏。受击模式默认在最后一次受击 10 秒后淡出，主动技能仍有瞬时特效。

<img src="docs/images/idle.gif" alt="待机" width="32%"> <img src="docs/images/arrow-hit.gif" alt="反弹箭矢" width="32%"> <img src="docs/images/break.gif" alt="护盾破碎" width="32%">

<img src="docs/images/recharge.gif" alt="护盾恢复" width="32%"> <img src="docs/images/swim.gif" alt="游泳姿态" width="32%"> <img src="docs/images/elytra.gif" alt="鞘翅滑翔" width="32%">

## 常规附魔

- **保护** 每级减少 5% 的护盾消耗。
- **火焰保护、爆炸保护、摔落缓冲** 每级减少 10% 对应伤害的护盾消耗。
- **弹射物保护** 吸收弹射物伤害或反弹弹射物时，每级少消耗 10% 护盾。
- **耐久** 护盾上限 = 基础上限 ^ (1 + 0.1 × 等级)。
- **效率** 每级增加 10% 的护盾恢复量。
- **荆棘** 每级反弹已吸收近战伤害的 15%。
- **无限** 护盾值高于当前生命值时，可抵挡致命伤害，包括 `/kill`。消耗与当前生命值等量的护盾，生命值不变。
- **绑定诅咒** 佩戴后无法主动取下。

保护类附魔沿用原版互斥规则。通过指令等方式叠加时，适用的减耗效果相加，超过 100% 的部分会恢复护盾。

## 特化附魔

普通能量护盾可以在铁砧上与任意护盾合并附魔。特化融合默认关闭，开启后默认可组合六种特化。左放雷电护盾，右放洋流护盾，就能得到雷电洋流护盾。

### 冲击护盾（冲击）

双击移动键冲刺，撞伤沿途的敌人。滑翔时双击可为鞘翅加速。

<img src="docs/images/impact-dash.gif" alt="地面冲刺" width="32%"> <img src="docs/images/impact.gif" alt="冲撞尸壳" width="32%"> <img src="docs/images/impact-flight.gif" alt="鞘翅助推" width="32%">

### 洋流护盾（激流）

游泳时持续向前推进。淋雨时双击移动键可以腾空冲刺，也能为鞘翅加速。

<img src="docs/images/tide-swim.gif" alt="水下激流" width="32%"> <img src="docs/images/tide.gif" alt="雨中冲刺" width="32%"> <img src="docs/images/tide-flight.gif" alt="雨中鞘翅助推" width="32%">

### 风暴护盾（力量）

每级增加一次空中跳跃。穿戴鞘翅时，先展开鞘翅，再按跳跃键消耗次数，沿视线方向加速。下落超过 1.5 格踩中敌人，或滑翔时撞到敌人，都会弹起并补满次数。力量在护盾上最高为 V 级。

<img src="docs/images/storm-jump.gif" alt="空中多段跳" width="32%"> <img src="docs/images/storm.gif" alt="连续踩踏反弹" width="32%"> <img src="docs/images/storm-flight.gif" alt="滑翔加速与撞击弹起" width="32%">

### 雷电护盾（引雷）

雷击攻击者。蓄满电后释放雷击光环，每道闪电最多击中三个目标。

<img src="docs/images/lightning-strike.gif" alt="雷击攻击者" width="49%"> <img src="docs/images/lightning.gif" alt="雷击光环与连锁闪电" width="49%">

### 冰霜护盾（冰霜行者）

脚下的水会凝结成霜冰。近战攻击者会减速并积攒寒意，持续受到霜冻伤害。寒意叠满后，敌人会被冰封。破盾时，对周围敌人造成范围伤害并施加寒意。

<img src="docs/images/frost-walk.gif" alt="踏水结冰" width="32%"> <img src="docs/images/frost.gif" alt="冰封近战攻击者" width="32%"> <img src="docs/images/frost-break.gif" alt="破盾时释放寒气" width="32%">

### 火焰护盾（火焰附加）

点燃近战攻击者。热量蓄满时释放火环，灼烧周围的敌人。

<img src="docs/images/flame-ignite.gif" alt="点燃近战攻击者" width="49%"> <img src="docs/images/flame.gif" alt="满热释放火环" width="49%">

冲击和洋流共存时，露天雨中双击方向键默认发动激流，其他时候发动冲刺。可在配置中改为优先冲刺。

适用于 Minecraft 1.20.1 (Forge)。客户端和服务端均需安装能量护盾与 Curios API。
