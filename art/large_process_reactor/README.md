# 大型工艺反应器

**3×3 方块占地、4 格高**的密闭工艺釜。冷银色十二边筒体直接落地，采用细拉丝金属、亮色压条、石墨色箍圈与工程塑料控制盒，保留像素仪表。没有基座、平台、支脚、爬梯、开盖机构或展示内构。

![大型工艺反应器](preview.png)

## 外部接口

物品方口嵌在圆拱封头顶端，流体圆口贴着拱肩斜面，两处开口均向内凹入。面向控制器时，右侧为 KU 小方形机械接口，左侧方口输出物品、圆管输出流体。背面为瓷绝缘环和铜接线端子，釜底外圈接收 HU。

1 OBJ 单位 = 1 方块，`+Y` 向上、`-Z` 为正面，原点为包络最小角。模型边界为 `(0,0,0)`–`(3,4,3)`，主筒轴心为 `X=1.5, Z=1.5`。

| 接口 | 所在方块格（XYZ，从零起） | 方块接驳面中心 | 接驳方向 |
|---|---|---|---|
| 顶部物品输入 | `(1,3,1)` | `(1.5,4,1.5)` | `+Y` |
| 顶部流体输入 | `(2,3,1)` | `(2.5,4,1.5)` | `+Y` |
| KU 输入侧 | `(0,1,1)` | `(0,1.5,1.5)` | `-X` |
| 物品输出侧 | `(2,1,1)` | `(3,1.5,1.5)` | `+X` |
| 流体输出侧 | `(2,2,1)` | `(3,2.5,1.5)` | `+X` |
| 背面 EU 输入 | `(1,1,2)` | `(1.5,1.5,3)` | `+Z` |
| 釜底外圈 HU 输入 | 底层八格外圈，排除 `(1,0,1)` | 各格底面 | `-Y` |

顶部流体入口仍从上方方块接驳，实际口沿位于圆拱斜面。`model.json` 中的 `mouth_position` 与 `mouth_normal` 记录了实际口沿中心和朝向。游戏内上方 GT6CE 流体管向下接通时，会显示短接管补齐口沿到方块面的距离。

HU 为实际圆筒底面与八格外圈相交的区域，面积合计 3.6875 平方格。成型后每个 HU 口均从底面接驳，同用控制器的 HU 缓冲。

## 游戏内建造

控制器 `ssite:large_process_reactor` 由加压浸出釜、熔盐反应器和碘化物沉积炉合成。把控制器放在第二层前方中央，也就是 OBJ 的 `(1,1,0)`。用建筑之杖可按固定结构放置零件，放大镜可核对缺少的方块。

| 层 | 结构 |
|---|---|
| 第四层 | 十字形五格。中心物品入口、出料侧上方为流体入口，其余三格放外壳 |
| 第三层 | 十字形五格。出料侧放流体出口，其余四格放外壳 |
| 第二层 | 十字形五格。前端控制器、中心外壳、背端 EU 接线端子，两侧分别为 KU 机械接口与物品出口 |
| 第一层 | 完整 3×3。中心外壳、外圈八格 HU 受热口 |

按端口面放置物品管、流体管与电缆，必要时用扳手打开连接。物品出口用输送带盖板抽取，流体出口用泵盖板抽取。将热板放在任一底层 HU 口正下方，热管从侧面送热到热板。KU 源的输出面直接朝向机械接口。普通传动轴传输 RU，KU 口应接蒸汽引擎或马达等 KU 源。

大型釜可执行三台单方块工艺机的全部配方，沿用原有 EU 消耗与工艺流体。釜内建立工况与加工时另需 64 HU/t。压力浸出需要侧面 KU 接口提供 16 KU/t 搅拌供能。GT6CE 1.0.7 的接口会独立消耗已存动力，空釜或断 EU 时仍会消耗 16 KU/t。停机时切断 KU 供应可避免继续空耗。潜行空手右键查看实际温度、压力与当前工况。

右键控制器打开专用面板。左侧青色区放进料，右侧琥珀色区取产物，中间为氩气、蒸馏水和 EU。顶部显示工况、釜内温度、绝对压力与储能，背包旁显示当前工艺和批次进度。物品槽和流体提示沿用 GT6CE 原生交互。

正面中央是一只 0–4 MPa 压力表，刻度从左下经顶部顺时针增至右下。`pressure_needle` 是独立 OBJ 部件，`model.json.pressure_gauge` 记录轴心、转轴、范围和导出时的读数。绕该轴的角度用 `(pa - preview_pa) / (max_pa - min_pa) * sweep_degrees` 计算。离线预览可通过「模拟压力」滑杆转动表针。

成型后游戏渲染读取 `ExoticProcessCore.K_PRESSURE` 同步的绝对压力（Pa）来转动表针。当前量程对应压力浸出，碘化物沉积的 10–100 Pa 在该刻度上接近零点，可查看实际读数。

## 文件

| 文件 | 用途 |
|---|---|
| [large_process_reactor.obj](large_process_reactor.obj) | 釜体及独立表针，2,355 个三角面、17 个具名部件 |
| [large_process_reactor.mtl](large_process_reactor.mtl) | 单材质定义 |
| [large_process_reactor_atlas.png](large_process_reactor_atlas.png) | 1024×1024 RGB 图集，64 像素/格，3 像素采样边距 |
| [model.json](model.json) | 包围盒、部件、接口、HU 面积与来源信息 |
| [preview.html](preview.html)（本地生成，不入库） | 自包含离线 WebGL 2 预览，支持旋转、缩放、七个视角、接口高亮、方块网格、部件选择和压力表演示 |
| [preview_sheet.png](preview_sheet.png) | 全貌、接电端子、顶部入口和 KU 接口总览 |
| [正面](preview_front.png)、[背面](preview_back.png)、[右侧](preview_side.png)、[左侧](preview_left.png)、[俯视](preview_top.png)、[底面](preview_bottom.png) | 实际 OBJ 离线渲染 |

OBJ、MTL 和图集保持同目录，使用最近邻采样、平面法线和背面剔除。本版没有剖视文件或内部构件。

材质的细拉丝、窄倒角与柔和反光带直接绘入颜色图集；金属板面去除块状杂色，控制盒采用平整的深色塑料表面。当前采用单张漫反射图集，不依赖 PBR 或预览器专用镜面效果，反光带不会随观察角度移动。

## 生成与检查

生成器是唯一美术输入，不直接修改 OBJ、MTL、图集或预览。Python 依赖 NumPy、Pillow；浏览器检查另需 Playwright 和本地 Chromium。总览图中文字体使用 `C:/Windows/Fonts/msyh.ttc`。

在仓库根目录运行：

```powershell
python scripts/models/build_process_reactor.py
python scripts/models/install_process_reactor.py
python scripts/models/build_process_reactor_gui.py
python scripts/models/inspect_process_reactor.py
python scripts/models/inspect_process_reactor.py --browser
```

几何入口为 `scripts/models/build_process_reactor.py`，材质为 `scripts/models/process_reactor_materials.py`，交互模板为 `scripts/models/process_reactor_viewer.html`。`scripts/models/install_process_reactor.py` 用同一生成输入更新运行时 OBJ、图集和各零件的方块美术。按仓库规则，`scripts/models/` 只在本地维护，换工作副本需同步这些输入及其共用依赖。

生成器检查包络、退化面、法线、面序与等比例 UV。独立检查器重新解析 OBJ/MTL，核对接口坐标、朝向、凹入的进料口和八个 HU 区域的面积。浏览器检查覆盖七个视角、接口高亮、网格、部件选择和表针随压力变化；报告及截图写入 `build/process-reactor-qa/`。

当前模型包生成到 `build/exports/large_process_reactor.zip`。首版资产保存在本地 `build/exports/large_process_reactor_v1.zip`，旧剖视文件移到 `build/process-reactor-retired/`，不参与本版导入。

## 图案来源

几何和主体像素贴图为原创。KU 图案沿用本仓库既有的 GT6 液体马达侧壳中央 8×8 图案，按冷银灰机壳染色，用作 0.25×0.25 格的机械接口；这不是上游统一的 KU 符号。源路径、校验和、裁切和染色记录见 `model.json.texture_references`。原资产采用 CC0，随模型附带[资产许可](gt6-LICENSE.assets.txt)及[完整许可文本](gt6-COPYING.assets.txt)。

双端 `./scripts/build.ps1 compileBoth --offline` 和 `./scripts/build.ps1 build --offline` 通过。NeoForge 1.21.1 隔离世界中，朝北与朝东两台釜均通过 GT6CE 物品管、流体管、EU 线缆、八个 HU 面与侧面 KU 口的接驳检查。北向釜经热管、热板、电缆与蒸汽引擎供能完成压力浸出，最高达到 2.5 MPa，两种产液均进入流体管。东向釜完成熔盐还原，盐饼与废载盐分别进入物品管和流体管。Forge 游戏内接驳未实测。

本地 NeoForge 服务端专项通过 `./scripts/build.ps1 -GradleArgs @(':neoforge:runServer', '-PssiteSmokeTest', '-I', 'scripts/testing/large-process-reactor-smoke.init.gradle', '--offline')` 启动。夹具使用测试专用世界和已有的本地服务端许可，日志位于 `build/large-process-reactor-smoke.log`。

NeoForge 客户端验证了成型前后显示、接管短节、背部线缆与 2,500,000 Pa 同步表针。截图位于 `neoforge/build/large-process-reactor-client-smoke/screenshots/`。
