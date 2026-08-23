# Applied Energistics 2 Unofficial Extended Life — 整合增强版

> 个人整合版 / Integrated build — 基于 AE2-UEL 源码、融合四个上游开源模组特性的 Forge 1.12.2 附属整合。

这是以 **AE2 Unofficial Extended Life（AE2-UEL）** 为基础，把 **AE2 Auto Pattern Upload、AE2 Favorites（AEF）、AE2 Recent Search** 三个附属模组的功能直接整合进源码形成的增强版。它在保留原版 AE2 工程、网络、存储机制不变的前提下，为合成与存储流程加入更顺手的易用功能。

## 功能

### 基础：AE2-UEL（Applied Energistics 2 扩展版）

- 1.12.2 时代仍在维护的 AE2 扩展分支，保留原版全部终端、合成、存储、网络功能。
- 与原版 AE2 存档兼容，不改变 AE2 核心机制。

### 一键上传样板（源自 AE2 Auto Pattern Upload）

- **样板终端 / 扩展处理样板终端**新增一个小按钮（编码按钮旁的 `↑`）。
- 点击后自动扫描当前 AE2 网络上的样板供应器（接口等），弹出**供应器选择界面**。
- 供应器选择界面支持：
  - **搜索**：按名称过滤供应器。
  - **分页**：供应器很多时翻页查看。
  - **自由排序**：鼠标悬停在某个供应器按钮上，按键盘 `↑` / `↓` 即可把它在列表中上移 / 下移，顺序按玩家本地保存。
  - **映射维护**：为不同配方类别维护与供应器名称的对应关系（`config/appliedenergistics2/recipe_names.json`）。
- 选定供应器后，把编码终端中已编码的样板直接写入该供应器的第一个空样板槽，随后清空输出槽，无需手动搬运。
- **JEI 联动**：从 JEI 转移配方时，会自动记录当前配方类别，供应器选择界面据此预填搜索关键字。

### 物品固定（源自 AEF / AE2 Favorites）

- 在 AE2 终端（ME 终端、合成终端、样板终端、无线终端、便携式单元等）中按 **Shift + 鼠标中键** 固定 / 取消固定物品。
- 被固定的物品会显示在物品列表的最顶端。
- 支持**流体终端**：Shift + 中键同样可固定流体。
- 固定项按玩家保存在本地，悬浮时以黄色高亮并带有“已固定”提示。

### 最近搜索（源自 AE2 Recent Search）

- 在 AE2 终端搜索框下方显示最近搜索记录，按 Minecraft 账号本地保存。
- 完全相同的搜索词不会重复记录，再次使用会移动到最上方。
- 支持 AE2 搜索语法（`@mod`、`#tag`、`$tooltip`、`*id` 等）。
- 支持**收藏搜索词**、**删除单条记录**、以及“立即搜索 / 仅填入搜索框”的点击行为设置。

## 适配版本

| 项目 | 版本 |
| --- | --- |
| Minecraft | `1.12.2` |
| Forge | `1.12.2`（GTNH RetroFuturaGradle / GregTechCEu 构建脚本） |
| Java（运行） | Java 8（1.12.2 运行环境） |
| Java（编译） | JDK 8 + JDK 21（Gradle daemon 需 21，编译器经 Jabel 生成目标字节码兼容 1.12.2） |
| 前置 | Applied Energistics 2（modid：`appliedenergistics2`，本整合即其增强版，无需额外安装） |
| 可选依赖 | **JEI**（启用 JEI 配方转移与供应器搜索关键字自动填充） |

> 该整合是 AE2-UEL 源码的增强版，已包含 AE2 本体，无需再单独安装 AE2。

## 使用方法

- 打开 **样板终端**（或扩展处理样板终端），编码好样板后点击编码按钮旁的 `↑`，在供应器选择界面挑选供应器并上传。
- 在任意 AE2 终端中，**Shift + 中键**点击物品 / 流体即可固定并置顶，再次点击取消。
- 点击终端搜索框，若存在最近搜索会在下方展开，可点击、收藏或删除历史记录。

## 配置与本地数据

- 供应器排序：`config/appliedenergistics2/provider_order.json`
- 配方名称映射：`config/appliedenergistics2/recipe_names.json`
- 物品 / 流体固定列表：`config/appliedenergistics2_favorites.json`
- 最近搜索历史：`config/appliedenergistics2_search_history.json`

## 注意事项

- **源码整合而非独立附属模组**：本整合直接改动 AE2-UEL 源码，添加的所有功能均位于 `appliedenergistics2` 这个 modid 内，不对原版 AE2 进程做任何变更，对已有存档安全。
- **客户端 / 服务器分工**：GUI 相关（供应器选择、固定、最近搜索、排序）全部在客户端完成；样板上传在服务器端处理，不影响网络同步。
- **供应器排序与映射是按玩家保存在本地客户端的**，换角色或换机器后排序会重置为该玩家本地配置。
- **流体固定**依赖流体槽渲染；若 AE2 版本调整了流体槽实现，可能影响高亮。
- **构建**：需要 JDK 21 运行 Gradle；中国大陆网络下 RetroFuturaGradle 拉取 GitHub 资源可能被墙，建议先缓存 JDK 8 工具链并设置 `GRADLE_USER_HOME`，详见构建脚本 `gradlew build` 相关说明。产出位于 `build/libs/`（`-dev` / `-sources` 为开发用，`*.jar` 为正式包）。
- 本项目未提供预先编译好的发布制品，需要自行编译，或使用本仓库发布的 Releases。

## 构建

```powershell
.\gradlew.bat build
```

正式包输出在 `build/libs/ae2-uel-<版本>.jar`。

## 上游项目

本整合由以下四个开源项目合并而成，在此向他们致谢：

- [**Applied-Energistics-2 (AE2-UEL)**](https://github.com/AE2-UEL/Applied-Energistics-2) — 基础本体，Forge 1.12.2 的 AE2 扩展维护分支。许可证：LGPL-3.0。
- [**AE2-Auto-Pattern-Upload**](https://github.com/GaLicn/AE2-Auto-Pattern-Upload) — 一键上传样板、供应器选择。许可证：MIT。作者：[GaLi](https://github.com/GaLicn)。
- [**AEF（AE2 Favorites）**](https://github.com/RunrunXi/AEF) — Shift+中键固定物品、置顶显示。许可证：MIT。作者：[RunrunXi](https://github.com/RunrunXi)。
- [**AE2-Recent-Search**](https://github.com/zh5112/AE2-Recent-Search) — 终端最近搜索、收藏与删除。许可证：MIT。作者：[zh5112](https://github.com/zh5112)。

## 许可证

本项目以 **AE2-UEL** 为基础，整体遵循其 **GNU LGPL-3.0** 许可证；整合进来的三个附属模组采用 **MIT** 许可证（相关版权归各自原作者所有）。使用 / 分发时请遵守 LGPL-3.0 对衍生作品的要求，并保留上游版权与许可声明。
