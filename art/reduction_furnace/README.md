# 还原炉外观

还原炉采用 GT6 风格的 16×16 单方块贴图。钢灰色外壳配深色密封炉门，正面可见铰链、机械锁柄和窄耐火砖衬观察口。工作时观察口变为暖橙色；这只表示正在加工，不表示炉温，也不模拟预热或保温。顶部是进料口，两侧是管口，背面是出料口，底面是受热接触面。

![正面待机与工作对照](front-preview.png)

![单方块待机与工作对照](block-preview.png)

![各面贴图](faces-preview.png)

## 生成入口

唯一绘制输入是本地生成器 [`scripts/models/build_reduction_furnace.py`](../../scripts/models/build_reduction_furnace.py)。预览复用 [`preview_single_blocks.py`](../../scripts/models/preview_single_blocks.py) 的方块投影。生成器只更新本机器的资源与预览，不覆盖其他机器；不要手改生成的 PNG 或模型 JSON。

在仓库根目录运行，依赖 Python、Pillow 与 NumPy，以及相邻的 GT6CE 检出：

```powershell
python scripts/models/build_reduction_furnace.py
```

中性机壳底层取自相邻 GT6CE 检出的 `core/src/main/resources/assets/gt6ce/textures/block/machines/basicmachines/roaster/colored/`，生成时该检出的 `gradle.properties` 声明版本为 **1.0.7**。底层预染钢灰色；炉门、观察口、接口与受热底面由本生成器绘制。没有复制宿主焙烧机的正面图案。

## 游戏资源

- 贴图：[`common/src/main/resources/assets/ssite/textures/block/machine/reduction_furnace/`](../../common/src/main/resources/assets/ssite/textures/block/machine/reduction_furnace/)，共六张 16×16 PNG。
- 模型：[`reduction_furnace.json`](../../common/src/main/resources/assets/ssite/models/block/machine/basic/reduction_furnace.json)、[`reduction_furnace_running.json`](../../common/src/main/resources/assets/ssite/models/block/machine/basic/reduction_furnace_running.json)、[`reduction_furnace_active.json`](../../common/src/main/resources/assets/ssite/models/block/machine/basic/reduction_furnace_active.json)。使用声明式配方机所查找的 `machine/basic` 路径。
- 方块状态：[`reduction_furnace.json`](../../common/src/main/resources/assets/ssite/blockstates/reduction_furnace.json)，覆盖四个水平朝向与全部 `lit`、`running` 组合。`lit=true` 使用暖橙观察口，只有 `running=true` 时仍使用暗色炉门。
- 物品模型：[`reduction_furnace.json`](../../common/src/main/resources/assets/ssite/models/item/reduction_furnace.json)。

以上图片是离线资源预览，不替代两个加载器的实际渲染验收。
