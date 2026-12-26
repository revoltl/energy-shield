# 2.3.0 特化护盾实现说明

开放六项附魔，沿用原版兼容关系、获取渠道和等级上限。效果读取 ShieldStats.level 的实际等级 L。火焰附加、引雷、冰霜行者留待第二阶段。

## 首批效果与验证要点

- 冲击。移动键 7 tick 内双击，距离 2 + 2L 格，伤害 1 + 3L，冷却 20 tick，首次撞敌返还 10 tick。沿路径扫掠，每次每目标只命中一次，撞墙结束。
- 洋流。水中主动游泳持续推进，退出游泳或离水结束。速度 6 + 6L 格/秒。露天淋雨双击按视角推进 4 + 4L 格，间隔 12 tick。游泳优先于雨推，雨推优先于冲击。
- 风暴。非滑翔下降超过 1.5 格，脚底跨越生物顶面触发。弹高 (L+1)(L+2)/2 + 2 格，半径 2 + L，伤害 min(8+8L, 2+2L+下落距离×(1+L)/4)。命中重置摔落，潜行取消弹起。
- 服务端验证佩戴、盾量、方向和冷却。高等级分段推进，避免速度包截断。破盾、卸下、死亡、切维度结束动作。
- 测试原版满级及指令 V 级、同时附魔、雨棚内外、陆地爬行、撞墙、连续踩踏和多人同步。

## 特效参考

导出目标为 26.4 Fabric。JSON 保留原始公式供参考。客户端复用 ShieldRenderer 的晶格、光环和粒子批次，以动作驱动重新设计的轨迹。以下图层是原始素材清单。

### [冲击护盾](冲击护盾.json) · 7.4 秒

碳晶壳常驻，冲撞对齐原片 3.35 秒命中波，碎片沿接触法线展开。

| 图层 | 类型 | 数量 | 色值 |
|---|---|---:|---|
| carbonShell | quad | 540 | #16D9FF #FFAF32 |
| cellLight | halo | 32 | #108CFF #FF8619 |
| joiningDust | point | 240 | #79F5FF #FFCE75 |
| circuitRims | quad | 540 | #B8FAFF #FFF0AE |
| carbonNodes | halo | 120 | #FFFBCD #FF9D23 |
| hexEdgeGlow | halo | 120 | #26C9FF #A6FFFF |
| impactCore | halo | 18 | #FFFCE6 #65EEFF |
| shockFront | halo | 360 | #BDFFFF #13BFFF |
| shockDust | point | 260 | #DFFFFF #27CDFF |
| impactShards | quad | 64 | #DBFFFF #FFCC59 |
| groundReflection | halo | 72 | #087CDE #48EAFF |
| dissolveBits | point | 180 | #7BEFFF #FFD17D |

### [洋流护盾](洋流护盾.json) · 12.0 秒

玻璃壳常驻，浪峰、泡沫和暗流沿速度反方向拖尾，离水播放退潮。

| 图层 | 类型 | 数量 | 色值 |
|---|---|---:|---|
| oceanGlass | quad | 180 | #0865CE #10DDBB |
| tidalBevel | quad | 180 | #087EF7 #28FFDB |
| c60Edges | quad | 180 | #249FFF #82FFF0 |
| pentInlay | quad | 60 | #20E9D3 #B4FFF9 |
| vertexPearls | point | 60 | #9AFFF5 #FFFFFF |
| nodeBloom | halo | 60 | #00DFFF #64FFE3 |
| edgeSurge | point | 180 | #44EFFF #F0FFFF |
| breakingWaves | quad | 480 | #087BEE #C5FFFF |
| crestGlow | halo | 240 | #00A8FF #52FFE5 |
| seaFoam | point | 360 | #71EFFF #FFFFFF |
| underCurrent | quad | 240 | #005FD9 #18ECEB |
| deepFlow | halo | 260 | #0057FF #00EAD6 |
| plankton | point | 260 | #26A9FF #B3FFF5 |
| bubbleRims | quad | 192 | #139EDF #B7FFFA |
| waterFoot | quad | 192 | #0877EA #56FFF0 |
| floorGlow | halo | 128 | #005CCE #00DEDE |
| tidalAssembly | point | 176 | #129DFF #BDFFF6 |
| ebbSpray | point | 168 | #23BFFF #D3FFFA |

### [风暴护盾](风暴护盾.json) · 9.0 秒

风刃环绕，风圈定位在踩踏点，上升电荷跟随玩家。两个 field 层用环形网格近似。

| 图层 | 类型 | 数量 | 色值 |
|---|---|---:|---|
| c60Plates | quad | 330 | #494EFF #09E5CB |
| c60Rims | quad | 220 | #A3B6FF #ABFFF3 |
| junctionFlux | halo | 220 | #789BFF #B2FFF9 |
| stormBlades | quad | 234 | #13D5ED #F4FFFF |
| bladeAfterglow | halo | 72 | #16CBE9 #DAFFFF |
| stormVapor | halo | 172 | #4055C9 #3ECCD9 |
| cycloneDust | point | 264 | #53CEFF #EDFFFF |
| shellLightning | quad | 216 | #357CFF #F1FFFF |
| lightningBloom | halo | 108 | #3269FF #91DDFF |
| stormFlash | halo | 36 | #6D6CFF #D4FFFF |
| thunderDischarge | point | 72 | #668EFF #E3FFFD |
| eyeRing | field | 1 | #526CFF #72F8EE |
| groundGale | quad | 148 | #526DFF #63EBDD |
| footMist | halo | 158 | #3F54C7 #49CACA |
| overloadWave | field | 1 | #69A4FF #D4FFFF |
| risingCharge | point | 105 | #657FFF #81FFF1 |
