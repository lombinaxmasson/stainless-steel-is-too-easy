# Stainless Steel is Too Easy

GregTech 6 Community Edition 的化工向附属。模组 id `ssite`，依赖 GT6CE（模组 id `gt6ce`），支持 Forge 1.20.1（Java 17）与 NeoForge 1.21.1（Java 21）。当前为 alpha 预览版 `0.1.0-alpha.1`，配方、注册 ID 与接口仍可能变动，不保证存档兼容。

## 内容

已有实现覆盖：

- **不锈钢与 AOD**：铬铁、铬、硅铁，坩埚化 AOD 转炉，以及 25 方块、六档材料的大型 AOD；开盖可见随内容量升降的熔池液面与固态渣层。
- **还原炉**：钢制 HU 单方块配方机，3 固体输入／3 固体输出、1 流体输入／1 流体输出，用于铬铁、硅铁和制铬。
- **水净化与卤水**：五级水净化、海水淡化与卤水综合利用。
- **石化与高分子**：原油蒸馏、芳烃与 C1–C5 平台化学品、聚烯烃、工程塑料与合成橡胶，以及线缆、密封件和润滑油等工业挂载。
- **半导体与电子制造**：三氯氢硅提纯、单晶生长、切片抛光、光刻刻蚀、封装与金属化，以及按树脂分代的电路基板。
- **冶金与萃取**：VAR 电弧炉、钛钒氯化、锆铪分离、铌钽萃取、铜镍钴锍、闪锌矿焙烧浸出电积，以及稀土与铀钍的萃取、核纯和燃料处理。
- **高端虚构材料精炼**：硅岩压力浸出与 TODGA 分离、钍瑞铌干燥氟盐还原，以及特林双温区低压碘化物沉积；含试剂再生、载盐净化和芯材回收。
- **供热与公用工程**：流化床工业供热与独立 HU 热网、化学链燃料床与再生床、天然气净化、气田、煤气化，以及小型炉与坩埚设备。
- **大型燃气涡轮外观**：GT6CE 四档大型燃气涡轮成型后显示低模机组，运行时转子和后联轴器同轴旋转。见[模型与游戏外观说明](art/large_gas_turbine/README.md)。
- **风力发电**：不锈钢机头与可装拆的玻纤风轮，受选址和天气影响，最高 8,192 RU/t，背面可接 GT6CE 发电机。
- **唱片与音乐介质**：黑胶压盘与 CD-R 分层刻录，支持导入自己的 OGG 曲目；音频保存在服务器曲库，附近玩家自动下载缓存并同步播放。

### 产业手册与内容索引

本地工作副本的 `docs/content/README.md` 是产业手册入口。按净水、炼油、高分子、冶金、电子、工业部件、精密制造、核工业、公用工程和唱片拆分。每篇列出原料、工序、设备、消费端与回收。

执行 `.\scripts\build.ps1 materialReport` 会为两端生成完整内容索引。打开 `forge/build/reports/material-uses/reference.html` 或 `neoforge/build/reports/material-uses/reference.html`，可查机器、结构件、普通物品和逐条配方。同目录的 `index.html` 可查材料、流体、形态和消费关系。生成说明见[编译与检查](#编译与检查)。

当前 GT6CE 1.0.7 中，`gt.recipe.calciner` 已注册配方表，尚未找到读取这张表的可放置设备。依赖这张表的工序在内容目录中保留物料与配方信息，其设备入口仍待补齐。

**旧存档提示**　光纤状态探头和超净间控制器不再接收 EU。加载旧存档时，这两台设备曾吸收的闲置 EU 会清零。通风单元和温控机仍需供电。

## 环境

Gradle 8.8 需要用 JDK 17 启动，NeoForge 编译再用 JDK 21；默认 `java` 是 25 时直接运行 `gradlew.bat` 会失败。Windows 下用仓库脚本，它会自己定位两个 JDK：

```powershell
.\scripts\build.ps1
```

也可以手动指定：

```powershell
$env:JAVA17_HOME = 'C:\path\to\jdk-17'
$env:JAVA21_HOME = 'C:\path\to\jdk-21'
$env:JAVA_HOME = $env:JAVA17_HOME
.\gradlew.bat compileBoth
```

## GT6CE SDK

编译使用 GT6CE addon SDK，结构、能量和工具集成还需要两端对应版本的完整 GT6CE jar。默认在 `../GregTech6CommunityEdition/GregTech6` 查找，其他位置用 `-Pgt6ceDir=` 指定。先在 GregTech6 根目录构建 API 与 SDK：

```powershell
.\gradlew.bat :api:assemble :minecraft:1.20.1-forge:addonSdkJar :minecraft:1.21.1-neoforge:addonSdkJar
```

产物在 `api/common/build/libs/` 与各版本的 `build/addon-sdk/` 下，也可以复制进 `libs/`（优先于旁边的检出）。升级 GT6CE 时改 `gradle.properties` 的 `gt6ce_version` 与 `gt6ce_api_version`，再运行：

```powershell
.\scripts\update-gt.ps1
```

IDE 里可以把 `core/src/api/java` 和 `multiversion/src/api/java` 挂到 SDK jar 上当源码。

## 编译与检查

```powershell
.\scripts\build.ps1
.\scripts\build.ps1 :forge:build
.\scripts\build.ps1 :neoforge:build
```

`compileBoth` 会编译两端并运行 `:forge:check` 与 `:neoforge:check`。共用的 JVM 检查覆盖熔池反应、流化床、HU 运输、批次照射、光纤探头、高级晶圆工艺、粉末床、超净间、工程材料、天然气、气田、煤气化与化学链双床，以及不启动图形窗口的 OBJ 渲染顶点检查。

`machineRuntimeTest` 检查机器状态变更、能量声明、菜单字段布局和有符号短整数往返，已接入两端 `check`。

`gasTurbineRenderTest` 检查大型燃气涡轮的六向定位、包围盒、顶点流、转动分组、机壳材质和启停插值，也检查燃气涡轮与照射反应堆的 VBO 合批，已接入两端 `check` 与 `compileBoth`。

流化床燃烧室、大型 AOD、燃料床和再生床也使用 VBO。对应的 `fluidizedBedRenderTest`、`furnaceRenderTest` 和 `chemicalLoopingRenderTest` 覆盖合批，并通过两端 `check` 接入 `compileBoth`。

两端的 `windTurbineTest` 检查出力曲线、风暴刹车、风场连续性、风轮重叠和四个朝向的渲染，已接入 `check` 与 `compileBoth`。

唱片的 `recordIndustryTest`、`recordDynamicRecipeTest`、`recordMediaTest`、`recordPlaybackTest` 也接入两端 `check` 与 `compileBoth`，分别检查制造链、曲目选择、音频协议/持久化和 PCM 播放游标。它们不替代真实音频与双客户端联机验收。

`compileBoth` 和两端的 `build` 还会生成材料用途报告和配方覆盖审计，并运行 `materialReportTest`。该测试也核对两端打包前的配方资源，包括 NeoForge 转换后的结果 ID、数量与重复键。只更新材料报告可以执行以下命令。

```powershell
.\scripts\build.ps1 materialReport
# 只生成一端：
.\scripts\build.ps1 :neoforge:materialReport
```

报告分别在 `forge/build/reports/material-uses/` 与 `neoforge/build/reports/material-uses/`。材料报告提供可搜索的 `index.html`、表格 `materials.md` 和结构化数据 `catalog.json`。`reference.html` 与 `reference.json` 另外提供机器、结构件、物品、工作台及机器配方、坩埚反应与移除规则的完整参考。材料、形态与配方关系来自当前代码，可选的本地 `docs/material-uses.json` 只补充规划用途。报告不替代游戏内验证。

配方覆盖审计复用同一批声明和合成 JSON，列出终端产物、外部供给输入、展示行、重复声明与结构异常。只更新审计可以执行：

```powershell
.\scripts\build.ps1 recipeAudit
# 只生成一端：
.\scripts\build.ps1 :neoforge:recipeAudit
```

审计分别在 `forge/build/reports/recipe-audit/` 与 `neoforge/build/reports/recipe-audit/`，包含 `recipe-audit.md` 和 `recipe-audit.json`。它不扫描宿主自动生成的配方，因此不能判断本附属配方是否与宿主配方重复；自定义机器的运行逻辑也可能超出展示行。审计不启动 Minecraft，不替代游戏内验收。

Forge 的可安装 jar 在 `forge/build/libs/`，NeoForge 的在 `neoforge/build/libs/`，安装时选和加载器对应的那一个。

## 开发运行

进游戏需要完整的 GT6CE 模组 jar，SDK 不能代替它。

Forge 发行 jar 是 SRG，开发运行会用 `fg.deobf` 转回 Mojang 名。在 GregTech6 里执行 `:minecraft:1.20.1-forge:distributionJar`；NeoForge jar 本身就是 Mojang 名，执行 `:minecraft:1.21.1-neoforge:build`。产物在对应版本的 `build/libs/`，也可以复制到 `libs/` 并保持文件名。

然后在本仓库：

```powershell
.\scripts\build.ps1 :forge:runClient
.\scripts\build.ps1 :neoforge:runClient
```

## 还原炉

用钢机器外壳、4 块耐火砖、2 块钢板和 2 个钢齿轮合成 `ssite:reduction_furnace`，首批不锈钢前可造。底面接 HU（可放在加热板上），顶面送入固体，后面取出固体；面向炉门时左侧送入流体、右侧排出流体。后面和右侧支持自动输出；后面接箱子可收集产物，留空时沿用 GT6 行为抛出物品，流体无接收方时留在输出罐。

还原炉使用独立的 `ssite.recipe.reduction_furnace` 表，共 8 条配方，涵盖铬铁（碳／焦炭）、硅铁（二氧化硅／石英岩）、铬酸钠焙烧、重铬酸钠和钙铬榴石制氧化铬，以及氧化铬还原。

额定 64 HU/t，单批运行，无温度、预热或保温。持续送入 64 HU/t 时，铬铁／硅铁需 150 个有效加工 tick，铬酸钠和重铬酸钠炉段各 80 tick，钙铬榴石制氧化铬需 64 tick，氧化铬还原需 120 tick。焙烧铬铁矿制铬酸钠时从左侧接入氧气。生产铬铁、硅铁或纯铬时从右侧接出一氧化碳。

断热保留进度。配方最低供热为 32 或 48 HU/t。低于门槛时机器暂停，宿主仍会清空当 tick 的热缓冲。满输出会阻止新批次开工。正面及运行态预览见[还原炉美术说明](art/reduction_furnace/README.md)。

### 纯铬来源

三条路线都先产三氧化二铬粉，再在还原炉用碳还原。每份三氧化二铬粉出 2 份铬粉，最低供热 48 HU/t。

| 原料 | 加工路线 | 产出 2 份铬粉所需主料 |
| --- | --- | --- |
| 铬铁矿 | 还原炉焙烧成铬酸钠，浴槽酸化成重铬酸钠，再进还原炉制三氧化二铬并回收一半纯碱 | 1 份铬铁矿粉 |
| 钙铬榴石 | 直接采矿或从石榴石砂离心分选，还原炉制三氧化二铬并副产硅灰石 | 3 份钙铬榴石粉，或按原有分选比例用 18 份石榴石砂 |
| 红宝石 | 浴槽用烧碱和蒸馏水分出三氧化二铬。普通红宝石副产铝酸钠，假红宝石副产氧化镁 | 6 份普通红宝石粉或 7 份假红宝石粉 |

铬铁矿的坩埚直熔和电解直出、钙铬榴石与假红宝石的电解直出，以及普通红宝石的离心直出由附属移除。铬粉仍可熔铸。

## 高端虚构材料精炼

三台单方块设备均以既有材料制造。顶面输入固体，底面输出固体，左侧输入流体，右侧输出流体，背面输入 EU。右键打开界面，潜行空手右键读取实际温压。Jade 可显示工况、进度和停机原因。

| 设备 | 实际加工门槛 | 公用工程 |
|---|---|---|
| 压力浸出机 `ssite:pressure_digester` | 180–220℃、2–3 MPa；硅岩精矿与活化浸出液 | 256 EU/t |
| 熔盐反应器 `ssite:molten_salt_reactor` | 500–650℃；干燥炉料或干盐；低于 455℃显示冻结 | 净化/再生 256 EU/t，还原 512 EU/t；氩气 1 mB/t |
| 碘化物沉积炉 `ssite:iodide_deposition_furnace` | 原料区 400–500℃、热端 1100–1300℃、10–100 Pa | 512 EU/t；氩气 1 mB/t、蒸馏水 2 mB/t |

预热与建立压力也消耗能源和公用工程。设备内置泵控与温控；缺电、缺气或缺冷却水会暂停并冷却/回压，恢复后重新建立工况，保留进度。完成批次遇到满输出会等待，不重复扣主料或重复产物。湿料不能直接投入熔盐反应器。

硅岩线需先合成 TODGA 专用萃取剂；钍瑞铌线需从氟化锂/钠/钾启动干盐净化；特林沉积消耗两根钨杆并回收一份钨粉和碘。TODGA 与载盐各回收 95%，浸出母液净化活化后回收 90%，均需补料。宿主的矿形态直出金属及钍瑞铌化合物直接电解被替换，已有纯金属和成品回炉保留；旧矿处自动化需要改接新链。

`compileBoth` 与两端 `check` 同时运行 `exoticProcessTest`、`exoticOreGateTest`、`exoticMetallurgyTest`，检查工况暂停/恢复、原矿边界和配方物料账。客户端及完整生存节奏仍需实测；本地详细流程见 `docs/exotic-metallurgy.md`。

大型工艺反应器 `ssite:large_process_reactor` 由这三台单方块设备升级，可执行它们的全部配方。结构占地 **3×3**、高 **4 格**，底层为中心外壳和八个 HU 口，上三层各为五格十字。控制器放在第二层前方中央，可用建筑之杖按结构布置其余零件。成型后显示圆拱釜，正面表针随釜内绝对压力转动。

物品与流体从顶部各自进入，同一侧的两层接口分别抽出物品与流体。另一侧直接接 KU 动力源，背面接 EU，底部八个 HU 口从下方接热板。大型釜沿用表中的 EU 和介质消耗，另需 64 HU/t，压力浸出时还需要 16 KU/t 搅拌。GT6CE 1.0.7 的搅拌口在空釜或断电时仍会消耗 16 KU/t，停机时可切断 KU 供应。接口分布见[大型工艺反应器的结构与模型说明](art/large_process_reactor/README.md)。

## 天然气田

大型气田在主世界最底层 **Y=-64** 生成，天然气泉逐格紧挨，铺成一整片单层椭圆，水平半径 18–22 格；上方是可抽取天然气的气腔，地表黄色草作为寻找线索。每个 4×4 区块区域有 `1/12` 概率出现气田；自定义世界若底部不是 Y=-64，则跳过生成。

泉片上方的 KU 采气平台扫描附近泉眼，整个气田的多台平台共享产气额度。额度仍按泉眼数量计算，因此连续泉片的额度高于旧版稀疏排列；旧气田的采气预算也按新版计划重新计算。

已有区块不会自动重建。查看新的连续泉片需要新世界或完全未生成过的区域；旧区块与新区块交界处可能保留两种布局。

## 风力发电

用 GT6CE 压机制作风力机头和玻纤风轮，两条配方均消耗 128 KU/t。机头需要不锈钢机器外壳和两根长不锈钢杆。风轮需要 16 块玻纤增强环氧板和一个不锈钢转子。

在主世界露天放置机头，给正面约 10.4 格直径的风轮留出空间。手持玻纤风轮右键装入，用扳手取回。拆下风轮会立即清空机头中剩余的 RU。空手右键查看当前风速、预计机械出力和运行状态。背面每次送出一个 8,192 RU 包，风况决定送包频率。接普通 IV 发电机时，额定出力为 5,632 EU/t。

风况随地区与天气变化，高度加成在海平面以上 64 格达到上限。前方障碍会削弱进风，扫掠区被挡、风轮互相重叠或风暴刹车时暂停出力。支架可用普通方块搭建。

## 自定义唱片

1. 准备**单声道 OGG Vorbis** 音频（8–96 kHz、不超过 16 MiB、最长 10 分钟），放入客户端游戏目录的 `config/ssite/music/`。首版不直接读取 MP3、WAV 或网络链接。
2. 用纸、铜箔和编号 1 的编程电路，在压机制作曲目模板。主手持有模板，在进入世界后执行客户端命令：

   ```text
   /ssite-music import my_song.ogg
   ```

   文件名决定曲名。上传并通过服务器校验后，曲目会进入当前世界的曲库；此时主手仍持有模板就会自动绑定。命令只读取导入目录里的直接文件，不接收任意目录路径。
3. 已有曲目可以用 `/ssite music list [页码]` 查看，点击条目准备 `/ssite music bind <曲目ID>`，主手持有模板后执行即可重新绑定。
4. 黑胶线依次将模板的曲目传到刻纹母盘、镍压模和成品；CD-R 用模板逐张刻录。模板、刻针和压模按配方保留。空白模板不能驱动这些加工工序。
5. 将成品放入原版唱片机。64 格内的玩家自动获取缺少的音频，缓存后播放；后来进入范围会追上服务端进度。拔盘、拆机、离开范围或断线后停止。声音受“唱片机／音符盒”音量控制，首次下载需要时间；服务器重启或唱片机区块重新加载后从头播放。

曲目文件按 SHA-256 标识，改文件名不会生成另一份音频。服务器曲库位于世界目录 `ssite/music/`，容量上限 512 MiB；客户端缓存位于 `config/ssite/music-cache/`，按使用时间淘汰，最多 256 MiB 或 64 首。上传最多同时 4 个、每玩家一次，每次开始间隔至少 10 秒；下载只允许正在附近播放的曲目，按玩家分片限速。OP 可用 `/ssite music remove <曲目ID>` 删除曲目，之后的配方查询和播放会拒绝该曲目；已开工或同 tick 已缓存的加工批次可能完成，但产物无法播放或继续加工。

保留已有 `ssite:vinyl_record`、`ssite:cd_record`、`ssite:record_template_trackone` 等注册 ID；模板 ID 中的旧名称不再绑定固定曲目。旧的无曲目数据模板需要重新绑定，无数据成品需要重新制造。音频不写入物品或区块 NBT，也不随模组发行。上传共享前需确认拥有相应的音频传播授权。

双端编译和 JVM 检查不能代替联机实测；导入、实际机器加工、自动化、声音、红石与 Mixin 的实机验收范围见本地 M8 文档。

## 美术资源

[工业贴图风格参考](art/texture_style_reference/README.md)收录三套草案、UV 重排的具体画法，以及方块面和 OBJ 图集的生成入口。

[大型工艺反应器](art/large_process_reactor/README.md)提供成型釜的 OBJ、图集、离线交互预览和模型生成命令。

## 扩展点

两端加载器共用 `common/` 里的代码。附属 jar 只打包本项目的类，GT6CE 由对应平台的宿主模组提供。

- `com.lombinaxmasson.ssite.chemistry.ChemistryRecipes` 是加配方的入口。
- 新材料经 `SsiteMaterials` 汇总，宿主配方机器、配方表和结构零件经 `SsiteMachines` 的 SPI 汇总。
- 有独立工艺逻辑的机器在 `SsiteMachines.machineDefinitions()` 汇总 `MachineDefinition`，由 `SsiteBehaviorMachines.create()` 关联工艺回调。SSITE 负责注册、库存、储罐、菜单和客户端渲染，继续使用 GT6CE 的结构、能量与工具接口。

## 许可

本模组使用 GNU Lesser General Public License 第 3 版或任何更新版本，SPDX 标识为 `LGPL-3.0-or-later`。`LICENSE` 与 `COPYING` 分别是 LGPL-3.0 与 GPL-3.0 原文，也放在 jar 的 `META-INF/licenses/` 下。

SSITE 的自定义机器运行代码改编自同许可的 GregTech 6 Community Edition 与 addon SDK 1.3.0，具体源码版本记录在相应文件的许可标头。
