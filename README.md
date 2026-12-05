# Create: Linked Drains

**Minecraft 1.21.1 · NeoForge · MIT**

机械动力（Create）附属模组。当前为项目骨架：Gradle 构建、NeoForge 元数据与 `@Mod` 主类已就位，玩法内容待实现。

仓库：<https://github.com/YunXianLI338/Create-Linked-Drains>

---

## 环境

| 项目 | 版本 |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.248（`[21.1,)`） |
| ModDevGradle | 2.0.143 |
| Gradle Wrapper | 8.8 |
| Java | 21 |
| Parchment | 2024.11.17 |
| 机械动力 Create | 6.0.10（`[6.0.10,)`） |

### 前置模组

- **机械动力 Create 6.0.10（必需）**：编译期依赖 `com.simibubi.create:create-1.21.1:6.0.10-280`。
- Ponder 1.0.82、Flywheel 1.0.6、Registrate `MC1.21-1.3.0+67` 由 `build.gradle` 一并声明。

## 构建与运行

```sh
# Windows
gradlew.bat build
gradlew.bat runClient
gradlew.bat runServer
gradlew.bat runData

# Linux / macOS
./gradlew build
```

- 构建产物：`build/libs/linked_drains-0.1.0.jar`，放入客户端 `mods/` 即可。
- 首次构建会下载依赖并执行 NeoForm 反编译，耗时较长；日志暂时没有输出并不代表卡死。
- `runServer` 首次启动后需把 `run/eula.txt` 改为 `eula=true`。
- `runData` 的输出写入 `src/generated/resources`，该目录已挂进资源源集；不要手改生成文件。

## 在 IDEA 中启动

用 IDEA 打开项目根目录，等待 Gradle 同步完成（项目 SDK 为 JDK 21）。可用运行配置：

| 配置 | 启动方式 | 用途 |
| --- | --- | --- |
| `Client` | Application（`net.neoforged.devlaunch.Main`） | 启动客户端，工作目录 `run/` |
| `Client (Gradle)` | Gradle `runClient` | 启动客户端，与 `gradlew runClient` 等价 |
| `Server` | Application | 启动专用服务器，首次需把 `run/eula.txt` 改为 `eula=true` |
| `Data` | Application | 运行数据生成，输出到 `src/generated/resources` |
| `Build` | Gradle `build` | 只构建，不启动 |

- `Client`、`Server`、`Data` 由 Minecraft Development 插件依据 `neoForge.runs` 生成：入口为 `net.neoforged.devlaunch.Main`，读取 `build/moddev/*RunProgramArgs.txt` 与 `*RunVmArgs.txt`，并用 `-Dfml.modFolders` 把 `build/classes/java/main`、`build/resources/main` 作为模组目录。
- 构建交给 Gradle：IDEA 的 **Build and run using** 保持 `Gradle`（delegated build），点 Run 前会先执行 Gradle 构建；`Client (Gradle)`、`Build` 等 Gradle 配置位于 `.idea/runConfigurations/`。
- 若运行配置未出现，执行 `File → Reload from Disk` 或重新同步 Gradle；模块名应为 `linked_drains.main`。
- `build/moddev/` 下的启动参数由 Gradle 生成。执行过 `clean` 后要先构建一次（`gradlew build` 或任一 run 配置）再启动，否则入口会找不到参数文件。

## 目录结构

```
linked_drains/
├─ build.gradle                     # ModDevGradle、运行配置、资源展开
├─ gradle.properties                # MC/NeoForge/Parchment 版本与模组元数据
├─ settings.gradle                  # 插件仓库与根项目名
├─ src/main/java/com/minecraft/linkeddrains/
│  └─ LinkedDrains.java             # @Mod 主类
├─ src/main/resources/
│  └─ META-INF/neoforge.mods.toml   # 1.21.1 形态（含 modLoader / loaderVersion）
├─ src/generated/resources/         # runData 输出（构建时生成）
├─ LICENSE                          # MIT
└─ README.md
```

## 元数据约定

- `mod_id` 为 `linked_drains`，同时出现在 `gradle.properties`、`@Mod` 注解与 `neoforge.mods.toml` 三处，改动时必须同步。
- 1.21.1 的 `neoforge.mods.toml` **必须**保留 `modLoader="javafml"` 与 `loaderVersion`，否则客户端会以 `Missing ModLoader` 拒载。
- 前置依赖在 `neoforge.mods.toml` 的 `[[dependencies.linked_drains]]` 中声明：`create [6.0.10,)` 为 `required`。
- 许可证为 MIT，作者 YunXian_LI。

## 作者与许可

作者：YunXian_LI

本项目以 [MIT 许可证](LICENSE) 发布。
