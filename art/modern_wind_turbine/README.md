# 现代三叶风力机外观草模

原创低多边形 OBJ，采用白色渐缩塔筒、红色叶尖、倒角机舱和分段罩壳。仅用于模型讨论，未接入游戏，也未定义配方、结构、RU/EU 接口或功率。

![预览](preview_sheet.png)

## 文件

- [完整 OBJ](modern_wind_turbine.obj)
- [独立转子 OBJ](modern_wind_turbine_rotor.obj)：保留整机坐标，包含轮毂及三片叶片。
- [MTL](modern_wind_turbine.mtl) 与 [256×256 图集](modern_wind_turbine_atlas.png)：与 OBJ 放在同一目录。
- [分组与枢轴](model.json)
- [整机](preview.png)、[正面](preview_front.png)、[侧面](preview_side.png)、[背面](preview_back.png)、[机舱近景](preview_nacelle.png)。

## 尺度与分组

1 单位 = 1 方块，+Y 向上，正面朝 −Z，基础底部 Y=0。轮毂枢轴为 `(0, 11.65, -1.03)`，转轴为 `+Z`，转子半径约 4.5 格。三片叶片按 120° 间隔布置，由渐缩扭转截面构成实体。

`rotor_hub`、`rotor_blade_1`、`rotor_blade_2`、`rotor_blade_3` 可共同旋转；塔筒、前段风力机头、后段发电机罩壳和细节保留独立分组。预览中的风速仪和航标灯仅为外观细节。

完整模型 2,696 个三角面、18 个命名组。OBJ 含显式 UV 与法线，使用一张图集，贴图建议最近邻采样。

## 生成与检查

源文件为本地忽略的 [生成器](../../scripts/models/build_wind_turbine.py)，依赖同目录公共几何工具、CPU 预览器、NumPy 与 Pillow。不要手改 OBJ、MTL、图集或预览。

```powershell
python scripts/models/build_wind_turbine.py
```

生成器检查有限坐标、非退化三角面、单位法线、绕序与法线一致性和 UV 范围，并从导出的 OBJ 重新读取生成预览。尚未验证游戏内渲染、遮挡、碰撞和动态净空。
