# 大型工艺反应器

**3×3 方块占地、4 格高**的密闭工艺釜。冷银色十二边筒体直接落地，采用细拉丝金属、亮色压条、石墨色箍圈与工程塑料控制盒，保留像素仪表。没有基座、平台、支脚、爬梯、开盖机构或展示内构。

![大型工艺反应器](preview.png)

## 外部接口

物品方口嵌在圆拱封头顶端，流体圆口贴着拱肩斜面，两处开口均向内凹入。左侧为 KU 小方形机械接口，右侧方口输出物品、圆管输出流体，背面为瓷绝缘环和铜接线端子，釜底外圈接收 HU。

1 OBJ 单位 = 1 方块，`+Y` 向上、`-Z` 为正面，原点为包络最小角。左右按模型的 `-X` / `+X` 定义，外部接管最远端仍限制在 `(0,0,0)`–`(3,4,3)`。主筒轴心为 `X=1.5, Z=1.5`。

| 接口 | 所在方块格（XYZ，从零起） | 方块接驳面中心 | 接驳方向 |
|---|---|---|---|
| 顶部物品输入 | `(1,3,1)` | `(1.5,4,1.5)` | `+Y` |
| 顶部流体输入 | `(2,3,1)` | `(2.5,4,1.5)` | `+Y` |
| 左侧 KU 输入 | `(0,1,1)` | `(0,1.5,1.5)` | `-X` |
| 右侧物品输出 | `(2,1,1)` | `(3,1.5,1.5)` | `+X` |
| 右侧流体输出 | `(2,2,1)` | `(3,2.5,1.5)` | `+X` |
| 背面 EU 输入 | `(1,1,2)` | `(1.5,1.5,3)` | `+Z` |
| 釜底外圈 HU 输入 | 底层八格外圈，排除 `(1,0,1)` | 各格底面 | `-Y` |

顶部流体入口仍从上方方块接驳，实际口沿位于圆拱斜面。`model.json` 中的 `mouth_position` 与 `mouth_normal` 记录了实际口沿中心和朝向。

HU 为实际圆筒底面与八格外圈相交的区域，面积合计 3.6875 平方格；没有为了覆盖完整方格添加方形台座。外圈八格是接口布局约定，中央底面不计，侧壁未另设 HU 接口。各格覆盖的几何面积不会改变拟定的接口角色，具体功率与结构检测尚未实现。

这些是美术接口约定，不代表当前游戏已采用该布局。内胆种类、配方、气氛、温压和损坏逻辑属于后续玩法实现，不依赖可见内构或开盖动画。

正面中央是一只 0–4 MPa 压力表，刻度从左下经顶部顺时针增至右下。`pressure_needle` 是独立 OBJ 部件，`model.json.pressure_gauge` 记录轴心、转轴、范围和导出时的读数。绕该轴的角度用 `(pa - preview_pa) / (max_pa - min_pa) * sweep_degrees` 计算。离线预览可通过「模拟压力」滑杆转动表针。

现有工艺机通过 `ExoticProcessCore.K_PRESSURE` 保存绝对压力（Pa），`ExoticProcessMachines` 已声明该字段供客户端读取。大型釜接入游戏后，渲染器可以读取同一单位的同步压力来转动指针。当前量程对应压力浸出，碘化物沉积的 10–100 Pa 在该刻度上接近零点。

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
python scripts/models/inspect_process_reactor.py
python scripts/models/inspect_process_reactor.py --browser
```

几何入口为 `scripts/models/build_process_reactor.py`，材质为 `scripts/models/process_reactor_materials.py`，交互模板为 `scripts/models/process_reactor_viewer.html`。按仓库规则，`scripts/models/` 只在本地维护，换工作副本需同步这些输入及其共用依赖。

生成器检查包络、退化面、法线、面序与等比例 UV。独立检查器重新解析 OBJ/MTL，核对接口坐标、朝向、凹入的进料口和八个 HU 区域的面积。浏览器检查覆盖七个视角、接口高亮、网格、部件选择和表针随压力变化；报告及截图写入 `build/process-reactor-qa/`。

当前模型包生成到 `build/exports/large_process_reactor.zip`。首版资产保存在本地 `build/exports/large_process_reactor_v1.zip`，旧剖视文件移到 `build/process-reactor-retired/`，不参与本版导入。

## 图案来源

几何和主体像素贴图为原创。KU 图案沿用本仓库既有的 GT6 液体马达侧壳中央 8×8 图案，按冷银灰机壳染色，用作 0.25×0.25 格的机械接口；这不是上游统一的 KU 符号。源路径、校验和、裁切和染色记录见 `model.json.texture_references`。原资产采用 CC0，随模型附带[资产许可](gt6-LICENSE.assets.txt)及[完整许可文本](gt6-COPYING.assets.txt)。

**当前仅交付美术资产，尚未接入 Forge/NeoForge 结构、碰撞、机器行为或渲染注册，也未做游戏内验收。**
