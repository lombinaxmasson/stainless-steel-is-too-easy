# 工业风力机：HBM 风格重绘

以现代三叶风机为基础，参考本地 HBM `industrial_turbine`、`turbinegas` 的粗法兰、分体机组、低饱和钢壳和硬像素金属明暗。重新绘制几何及贴图，没有读取或复制 HBM 资源作为生成输入。仅为 OBJ 美术草模，尚未接入游戏。

![模型预览](preview_sheet.png)

## 文件

- [完整 OBJ](wind_turbine_hbm.obj)、[独立转子](wind_turbine_hbm_rotor.obj)
- [MTL](wind_turbine_hbm.mtl)、[图集](wind_turbine_hbm_atlas.png)：导入时与 OBJ 放在同目录，最近邻采样。
- [分组与枢轴](model.json)
- [整机](preview.png)、[机舱](preview_nacelle.png)、[转子](preview_rotor.png)、[正面](preview_front.png)、[侧面](preview_side.png)、[背面](preview_back.png)。

## 造型与尺度

灰绿齿轮箱与发电机罩壳、石墨轴承筒、冷银厚法兰、脏白叶片与塔筒，警示色仅用于护栏和局部危险边。补充叶根夹具、轮毂紧固件、塔顶检修踏板、爬梯护笼、走线和塔底控制柜。

1 单位 = 1 方块，+Y 向上、前方为 −Z。轮毂枢轴 `(0, 10.7, -1.78)`、旋转轴 `+Z`，转子半径约 5.2 格。四个 `rotor_*` 组共同旋转。单独转子 OBJ 保留整机坐标。

模型 7,020 三角面、33 组；图集 2048×2048，按每格 64 像素展开，叶片与塔筒不拉伸方形贴图片。

## 生成和检查

生成器为 [build_wind_turbine_hbm.py](../../scripts/models/build_wind_turbine_hbm.py)，材质绘制为 [wind_turbine_hbm_materials.py](../../scripts/models/wind_turbine_hbm_materials.py)，均位于本地忽略的脚本目录。依赖现有几何/UV/预览工具、NumPy 和 Pillow。

```powershell
python scripts/models/build_wind_turbine_hbm.py
```

生成器检查坐标、法线、非退化三角面、绕序与 UV 范围，预览从导出的 OBJ 重新读取。尚未进行游戏内验证。第一版完整保留在 [原目录](../modern_wind_turbine/README.md)。
