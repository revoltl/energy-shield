> Forge 1.20.1 的风暴护盾使用力量 III。以下为 1.21.1 基线，移植进度见[分支计划](../forge-1.20.1.md)。

# 2.6.2 特化护盾实现说明

六种特化在护盾上互斥，保留原版获取渠道和等级上限。效果读取 ShieldStats.level 的实际等级 L。多附魔按表格顺序从上到下匹配，所有子系统使用同一个结果。

| 形态 | 附魔 | 字色 | 画面 |
| --- | --- | --- | --- |
| 冲击 | 冲击 II | #FFDF36 | 琥珀金晶格与黄色尾迹 |
| 洋流 | 激流 III | #24F99A | 翠绿水波与上浮气泡 |
| 火焰 | 火焰附加 II | #FF503C | 赤红火冠和余烬 |
| 风暴 | 风爆 III | #D787FF | 紫色双向风刃与起跳风环 |
| 雷电 | 引雷 I | #498BFF | 钴蓝导线与青白电弧 |
| 冰霜 | 冰霜行者 II | #DAFAFF | 冰白晶格和六角霜晶 |

客户端在加载物品图集时保留 energy_shield_base.png 的冷暖分区，分别映射双主色并还原阴影和高光，继承原始帧序列、透明度和动画元数据。资源包可用 assets/energy_shield/textures/item/specialization/ 下的 impact、tide、flame、storm、lightning、frost 同名 PNG 和动画元数据覆盖对应主体。

[元素护盾的战斗数值与原版冰霜行者规则](元素护盾玩法草案.md)

| 火焰爆发 | 冰封与霜冰 | 连锁放电 |
| --- | --- | --- |
| ![火环](flame-action.png) | ![冰封](frost-action.png) | ![电弧](lightning-action.png) |

## 首批效果与验证要点

- 冲击。移动键 7 tick 内双击，距离 2 + 2L 格，伤害 1 + 3L，冷却 20 tick，首次撞敌返还 10 tick。沿路径扫掠，每次每目标只命中一次，撞墙结束。
- 洋流。水中主动游泳持续推进，退出游泳或离水结束。速度 6 + 6L 格/秒。露天淋雨双击按视角推进 4 + 4L 格，间隔 12 tick。游泳优先于雨推。
- 风暴多段跳。落地后获得 L 次空中起跳机会，地面起跳不消耗次数，松开跳跃键再按触发。初始竖直速度为 0.45 + 0.06L 格/刻，极高等级平滑限速。踩踏触发时补满 L 次，不能超出上限。
- 冲击只改变水平速度，保留客户端跳跃和下落速度。冲击和雨天洋流的距离指主动推进阶段，结束后保留惯性，由原版阻力、重力和碰撞决定后续滑行距离。
- 风暴风刃、洋流气泡和待机水环随身体旋转。运动尾迹朝推进方向，踩踏波纹留在触发位置。
- 鞘翅滑翔。冲击和淋雨激流按输入方向叠加一次速度，保留飞行动量和原版姿态。风暴跳跃、踩踏停用。
- 风暴踩踏。非滑翔下降超过 1.5 格，脚底跨越生物顶面触发。弹高 (L+1)(L+2)/2 + 2 格，半径 2 + L，伤害 min(8+8L, 2+2L+下落距离×(1+L)/4)。命中重置摔落，潜行取消弹起。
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

### [雷电护盾](雷电护盾.json) · 8.0 秒

| 图层 | 类型 | 数量 | 色值 |
|---|---|---:|---|
| C60Shell | quad | 371 | #2246EA #79F5FF |
| EdgeConductors | quad | 371 | #4ABFFF #F0FFFF |
| PentagonalLocks | quad | 123 | #865EFF #B8FCFF |
| CarbonGlow | halo | 41 | #294AFF #42DDFF |
| CarbonPins | point | 41 | #9CEBFF #FFFFFF |
| PentHeart | halo | 16 | #633AFF #99F6FF |
| SurfaceCharge | point | 220 | #487DFF #B1FAFF |
| ArcNetwork | quad | 396 | #2662FF #EDFFFF |
| ArcBloom | halo | 132 | #3148FF #48DAFF |
| IonMist | halo | 99 | #243BFF #377DFF |
| CoronaBurst | quad | 264 | #394CFF #DFFFFF |
| BurstSparks | point | 288 | #FFFFFF #467BFF |
| AssemblyDust | point | 206 | #56A0FF #C6FFFF |
| GroundCharge | halo | 88 | #2339D9 #397EFF |
| GroundCorona | point | 77 | #4B7BFF #A5F7FF |

### [火焰护盾](火焰护盾.json) · 7.5 秒

| 图层 | 类型 | 数量 | 色值 |
|---|---|---:|---|
| carbonShell | quad | 228 | #FF3009 #FF991B |
| moltenEdges | quad | 343 | #FF4B06 #FFF3A0 |
| pentInlay | quad | 38 | #FF9D19 #FFF7B4 |
| seamGlow | halo | 343 | #FF3103 #FFAC22 |
| carbonNodes | halo | 38 | #FF670A #FFE26A |
| carbonPins | point | 38 | #FFE079 #FFFFDB |
| heatWave | halo | 99 | #FF4906 #FFCB40 |
| flameBlades | quad | 447 | #FF3103 #FFF479 |
| flameAura | halo | 279 | #FF2B02 #FFB425 |
| fireCrown | halo | 117 | #FF4204 #FFD239 |
| fireDust | point | 215 | #FF6A0B #FFF4A4 |
| groundFire | halo | 116 | #FF3303 #FFB827 |
| groundRings | quad | 81 | #FF5B08 #FFDF60 |
| eruptionRing | quad | 60 | #FF5C09 #FFF4A5 |
| shockFire | halo | 96 | #FF3505 #FFB41F |
| burstCinders | quad | 71 | #FF5A09 #FFF6A2 |

### [冰霜护盾](冰霜护盾.json) · 8.0 秒

| 图层 | 类型 | 数量 | 色值 |
|---|---|---:|---|
| c60_shell | quad | 653 | #1256DD #E1FFFF |
| cyan_pentagons | quad | 43 | #08DFFF #76FFF4 |
| carbon_nodes | halo | 87 | #45DAFF #F4FFFF |
| frost_engrave | quad | 392 | #65D7FF #F0FFFF |
| plate_glow | halo | 23 | #236AFF #39FFF5 |
| rime_dust | point | 188 | #82DFFF #F2FFFF |
| ground_breath | halo | 130 | #255EDB #6DEAFF |
| ground_ice_ring | field | 1 | #3D99FF #A1FFFF |
| cold_current | halo | 115 | #347BEF #80F7FF |
| assembly_snow | point | 136 | #469FFF #D4FFFF |
| freeze_wave | halo | 79 | #40BFFF #D4FFFF |
| impact_ring | field | 1 | #4CABFF #CEFFFF |
| ice_chips | quad | 102 | #4C9DFF #DBFFFF |
| shatter_sparkle | point | 199 | #5CB5FF #F3FFFF |
| white_crystal_burst | quad | 197 | #72D7FF #FFFFFF |
| white_crystal_glow | halo | 49 | #67CEFF #F3FFFF |
| last_blue_rime | halo | 61 | #2865D9 #65CFFF |
