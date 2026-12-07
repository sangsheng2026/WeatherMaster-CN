# 中国大陆网络优化版 · 修改说明

本仓库基于 [PranshulGG/WeatherMaster](https://github.com/PranshulGG/WeatherMaster)（v3.11.0，commit `11828aad`）修改，
目标是让 App 在**中国大陆、不使用代理**的网络环境下也能正常、快速地加载天气。

原版遵循 **GPL-3.0**，本修改版同样遵循 GPL-3.0，并在此说明全部修改内容。

---

## 一、问题现象

- 打开 App 后首页长时间没有天气，底部弹出「服务器未能及时响应」；
- 打开代理后一切正常；
- 首页标题一直显示坐标（如 `37.76943, 112.55863`），从不显示城市名。

## 二、根因（实测）

原版在请求天气**之前**，会串行执行一次「设备位置检查」，其中包含一次**反向地理编码**：

```
WeatherManager.invoke()
  └─ updateDeviceLocationPosition()          ← 必须先跑完，天气才发请求
       ├─ 取设备位置
       ├─ 判断是否移动超过 1km
       └─ 移动了 → GET https://nominatim.openstreetmap.org/reverse
                    ↑ 该域名在中国大陆被阻断（DNS 污染 + TCP 无响应）
                    OkHttp connectTimeout = 30s
```

实测数据（一加 12 / Android 16 / 无代理）：

| 项目 | 结果 |
|---|---|
| `api.open-meteo.com`（天气） | 200 / 1.79s |
| `air-quality-api.open-meteo.com` | 200 / 1.22s |
| `geocoding-api.open-meteo.com` | 200 / 3.20s |
| `secure.geonames.org` | 200 / 0.82s |
| `api.github.com` | 200 / 1.71s |
| **`nominatim.openstreetmap.org`** | **无响应（12s 超时 / SYN-SENT 持续 40s+）** |

因此：天气服务器本身没有问题，**是地名查询把天气请求堵了 30 秒**。
时间戳证据：App 进程 18:31:10 启动，天气数据 18:31:43 才写入数据库；而到 Open-Meteo 的连接一建立，1 秒内就返回成功。

此外还有三个次要问题：

1. **地名更新后首页不刷新**：城市名写入了数据库，但内存中的 `activeLocation` 快照没有同步，所以即使代理可用、地名查询成功，标题仍显示旧值。
2. **刷新指示器被辅助请求拖长**：`SourceDataRepository.getData()` 用 `coroutineScope` 等待天气 + 空气质量 + 预警全部结束，`setLoading(false)` 被推迟。
3. **首次启动需联网才能完成初始化**：`IntroScreenViewModel.saveDeviceLocation()` 先同步等待地名查询，再保存位置。

---

## 三、修改内容

| 文件 | 修改 | 目的 |
|---|---|---|
| `data/repository/WeatherContextRepository.kt` | 位置**先落库**（坐标 + 离线国家码），地名查询改为**后台协程**并加 `withTimeoutOrNull(5s)`；国家码查询限 2s；新增 `addressResolutionScope` | 地名查询不再阻塞天气 |
| `feature/intro/IntroScreenViewModel.kt` | 首次启动的地名查询限 5s，并加入离线城市名回退 | 首次启动不再可能卡 30 秒 |
| `core/managers/LocationManager.kt` | `writeLocations()` 中新位置同步进 `locationStore.activeLocation` | 修「地名更新但首页不刷新」 |
| `core/managers/WeatherManager.kt` | 天气结果一到就 `setLoading(false)`，不再等空气质量 / 预警 | 刷新指示器只跟天气走 |
| `data/provider/devicelocation/ChinaOfflinePlaceIndex.kt`（新增） | 离线城市名索引：509 个中国省市中心点，取最近点（≤100km），市级优先于省级 | 中国大陆无需联网即可显示「太原市」这类地名 |
| `app/src/main/assets/cn_places.json`（新增） | 紧凑的省市中心点数据（31.8 KB） | 同上 |
| `core/di/AppModule.kt` | 为 `WeatherContextRepository` 补齐新依赖 | 依赖注入 |
| `core/network/github/GithubApi.kt`、`feature/main/MainScreen.kt`、`feature/settings/about/AboutScreen.kt`、`feature/settings/sources/WeatherSourcesScreen.kt` | 更新检查与「源码 / 报告问题 / 新增数据源」链接从上游仓库改为本仓库 | 原版把更新检查的仓库地址写死成上游，导致装了这个修改版后仍被提示「有新版本」 |
| `WeatherManager.kt`、`BaseRepository.kt` | 刷新失败时输出一行 `Log.e` | 便于排查「首页空白且没有提示」这类静默失败 |

新增的离线索引完全在本地运行：不联网、不上传坐标、不引入新的第三方库。

## 四、修改后的实测效果

| 场景 | 原版 | 修改版 |
|---|---|---|
| 首次添加位置 → 首页出天气 | 32 秒 | **4 秒** |
| 冷启动 → 首页 | 受 30s 阻塞影响 | **2 秒** |
| 首页标题 | `37.81195, 112.59257` | **太原市**（离线解析） |
| 刷新指示器 | 等天气 + 空气质量 + 预警 | 天气返回即结束 |

天气来源、空气质量来源、预警来源均**未做任何改动**；其他国家和地区的使用行为不受影响（离线索引只在判定为中国大陆境内时启用）。

## 五、数据来源与许可

`app/src/main/assets/cn_places.json` 由公共行政区划边界数据（阿里云 DataV.GeoAtlas，`geo.datav.aliyun.com`）提取省/市行政中心点生成，
生成脚本见 `tools/build_cn_places.py`。该数据仅包含地名与中心点经纬度。

## 六、已知限制

- 离线索引到**地级市/区**粒度，不是街道级精度；距离最近城市中心超过 100km 时不使用（保留坐标名）。
- 地名固定为中文，不随界面语言变化。
- 台湾省的分级数据源缺失（生成时 404），该区域会退回到「省级」或坐标名。
- 原版的代理环境下行为不变，联网地名查询仍然保留（后台执行，成功后覆盖离线名）。

## 七、上游同步建议

以上修改都是独立的、可单独提交的补丁，建议按顺序分成 4 个 PR：
1. `fix: do not block weather refresh on reverse geocoding`
2. `fix: keep active location in sync`
3. `fix: stop refresh indicator at core weather result`
4. `feat: offline reverse geocoding for China`

---

## 八、3.11.0-cn2 增量修改（2026-11-16）

这一版只动界面与默认值，不涉及数据源实现。

| 文件 | 改动 | 原因 |
|---|---|---|
| `core/model/sources/Source.kt`（新增函数） | `defaultWeatherSourceFor(countryCode)`：中国返回 `Source.CHINA`，其他地区返回 `Source.OPEN_METEO` | 统一「默认数据源」的判断 |
| `feature/intro/IntroScreenViewModel.kt` | 保存设备位置时按境内判断写入 `source`（原版硬编码 `OPEN_METEO`） | 首次安装添加位置时，中国用户直接拿到国内数据源 |
| `feature/editlocation/EditLocationScreen.kt` | 编辑位置页的「天气数据源」在 `countryCode == CN` 且当前为 `OPEN_METEO` 时显示并保存为 `CHINA` | 老用户点开「笔」即可切到国内源 |
| `feature/settings/SettingsScreen.kt` | 「支持」条目替换为「项目仓库」（GitHub 图标 + 仓库链接）；移除 Discord 条目；删除捐赠对话框与相关代码 | 二次分发不应再有原作者赞助入口 |
| `feature/settings/background/BackgroundUpdatesScreen.kt` | 删除「更新」分组（后台更新开关）与「更新间隔」；保留后台任务信息 / Gadgetbridge / 电池优化 / 新版本提示 / 帮助 | 页面精简 |
| `feature/settings/background/WorkerInfoScreen.kt` | 文案中文化 | |
| `feature/settings/appearance/AppearanceScreen.kt` | 「Tablet layout」中文化 | |
| `feature/settings/notifications/NotificationsScreen.kt` | 「Alert notifications」中文化 | |
| `feature/apikeyconfig/ApiKeysConfigScreen.kt`、`feature/main/ui/MainScreenDialogs.kt` | 提示文案中文化 | |
| `feature/settings/about/AboutScreen.kt` | 版本卡片改名「WeatherMaster 大陆版」，副标题改为 `v<versionName> · Build <versionCode>`；新增「项目仓库」入口；修复版本号分隔符乱码 | |
| `feature/settings/about/terms/TermsConditionsScreen.kt` | 全文重写为中文，并按 GPL-3.0 二次分发说明权责；联系方式改为仓库 issue | 原版条款是英文且指向原作者邮箱 |
| `feature/settings/about/privacy/PrivacyPolicyScreen.kt` | 全文重写为中文，补充「中国境内城市名离线解析、不联网」的说明 | 同上 |
| `feature/shared/components/ChangelogContent.kt` | 更新日志改为本项目的中文变更记录；标题前缀 `#` 去掉 | 原版日志是上游英文 |
| `core/prefs/AppPrefs.kt` | 默认值调整：`appTheme = System`、`isDynamicTheme = true`、`isFroggyLayout = false` | 与维护者的日常设置一致 |
| `app/build.gradle.kts` | `versionName = 3.11.0-cn2`、`versionCode = 69` | |
| `res/values*/strings.xml` | `setting_background_updates_secondary` 描述去掉「更新间隔」 | 与精简后的页面一致 |

注意：`AppPrefs` 的默认值只对**全新安装**生效，已保存的偏好不会被覆盖。

---

## 九、3.11.0-cn3 增量修改（2026-11-16）

| 文件 | 改动 | 原因 |
|---|---|---|
| `feature/main/MainScreenViewModel.kt` | 删除 `init` 里的 `checkForUpdates()`、`checkForUpdates()` 函数本身，以及 `GithubRepository` / `@ApplicationContext Context` 两个构造依赖 | 启动时不再做更新检查 |
| `feature/main/MainScreen.kt` | 删除监听 `uiState.isNewVersionAvailable` 的 `LaunchedEffect`（弹 snackbar 那段） | 不再弹「有新版本可用」 |
| `feature/settings/about/AboutScreen.kt` | 版本卡片去掉刷新按钮与 `AboutScreenViewModel` 调用，只保留「名称 + 版本号」 | 同上，关于页不再触发检查 |
| `feature/settings/background/BackgroundUpdatesScreen.kt` | 删除「显示『有新版本可用』提示」开关 | 该开关已无意义 |
| `core/utils/weather/cache/WeatherCachePolicy.kt` | `shouldReturnWeatherCache()`：手动刷新直接返回 `ERROR`（走网络），删掉 `REFRESH_TOO_EARLY` 分支 | 去掉「请在 15 分钟后再刷新」的冷却限制 |
| `app/build.gradle.kts` | `versionName = 3.11.0-cn3`、`versionCode = 70` | |

**关于误报新版本的根因**：原逻辑是 `firstTag != currentTag` —— 只判断「线上最新 tag 是否等于本地 tag」，而不是「线上是否比本地新」。当本地构建比 Release 新（比如刚编完还没发布），它会判定为「有新版本」；并且该结果会以 `currentTag/lastFetchedTag` 写进数据库缓存 2 小时，于是**每次打开都重复提示**。cn3 直接把检查去掉了，不去修这个比较逻辑。

---

## 十、3.11.0-cn4 增量修改（2026-11-16）

| 文件 | 改动 | 原因 |
|---|---|---|
| `core/ui/navigation/PredictiveBackController.kt`（新增） | 反射调用 `OnBackPressedDispatcher.setOnBackInvokedDispatcher(null / window.onBackInvokedDispatcher)`，运行时解除/恢复与窗口 `OnBackInvokedDispatcher` 的绑定 | 关闭后系统拿不到 back 动画回调，侧滑返回退回普通返回路径，没有预览动画；恢复绑定时无需重启 |
| `MainActivity.kt` | `super.onCreate` 之后 `attach(this)` + 按偏好 `setEnabled(...)` | 启动时应用开关状态 |
| `core/prefs/AppPrefs.kt`、`AppPrefsState.kt` | 新增 `isPredictiveBackEnabled`（默认 `true`）及 setter | 持久化开关 |
| `feature/settings/appearance/AppearanceScreen.kt` | 「布局」分组新增「预测性返回手势」开关，切换时即时调用 controller | 用户可在设置里关掉 |
| `core/ui/navigation/NavTransitions.kt` | 转场由纯 fade（550/400ms）改为短距离 slide + fade（push 280/240ms，pop 240/260ms） | 原来的整页慢淡出叠在系统预测预览上，松手后有明显"停半拍"，且没有方向感 |
| `app/build.gradle.kts` | `versionName = 3.11.0-cn4`、`versionCode = 71` | |

**实现说明**：`android:enableOnBackInvokedCallback` 是 manifest 静态属性，运行时无法直接改，所以这里走的是 AndroidX `OnBackPressedDispatcher` 与窗口 dispatcher 的绑定关系——该 setter 在平台类上是 public、被 AndroidX 标了 `@RestrictTo`，因此用反射调用并 `runCatching` 兜底：万一将来版本移除该方法，开关退化为无操作，不会崩溃。Android 13 以下（API < 33）本身没有预测性返回，开关不产生行为。

> **⚠ 2026-11-16 晚更正：这套方案是无效的，cn5 已删除。**
>
> 实测（用户反馈 + 复看录屏）：解绑 `OnBackPressedDispatcher` 只让页面内容不再接收返回动画回调，**系统的返回预览（窗口缩小成圆角卡片、露出下层）依然照常播放**——那部分由系统在「App 声明支持 predictive back」时自行渲染，不走 App 的 callback。所以开关按下去只有"页面不跟手"的副作用，用户看到的预览一点没少。
>
> 结论：**运行时关不掉预测性返回，唯一可靠的方式是 manifest 的 `android:enableOnBackInvokedCallback="false"`**（静态、全局、需要重装/升级才生效）。cn5 就是这么做的：删掉开关与 `PredictiveBackController`，改为关闭该属性。

---

## 十一、3.11.0-cn5 增量修改（2026-11-16 晚）

| 文件 | 改动 |
|---|---|
| `app/src/main/AndroidManifest.xml` | `<application>` 加 `android:enableOnBackInvokedCallback="false"` —— 真正关闭预测性返回 |
| `core/ui/navigation/PredictiveBackController.kt` | **删除**（运行时方案无效） |
| `MainActivity.kt` | 删除 `attach` / `setEnabled` 调用与 import |
| `core/prefs/AppPrefs.kt`、`AppPrefsState.kt` | 删除 `isPredictiveBackEnabled` 字段、初始化与 setter |
| `feature/settings/appearance/AppearanceScreen.kt` | 删除「预测性返回手势」开关，`activity` 类型改回 `Activity` |
| `app/build.gradle.kts` | `versionName = 3.11.0-cn5`、`versionCode = 72` |

`NavTransitions.kt` 的转场调整（短距离 slide + fade）保留，它与预测性返回无关，是独立的观感改进。

## 十二、3.11.0-cn6 增量修改（2026-11-22）

### 1. 详情页「暂无天气数据」修复

**根因**：China（小米天气）接口只提供当前的湿度/气压/露点等，**没有逐时序列**；而所有详情页的判断是「整列只要有一个 `null` 就当无数据」，于是湿度、气压、露点、紫外线、能见度详情页全部空白。首页读 `current`，所以首页正常——这才是「首页有数、点进去没数」的真正原因，与网络无关。

| 文件 | 改动 |
|---|---|
| `core/network/sources/weather/china/ChinaHourlySupplement.kt` | **新增**：轻量 Open-Meteo 请求（只取缺的 5 个逐时字段，8 秒超时，失败静默） |
| `core/network/sources/weather/china/ChinaRepository.kt` | 补充请求与小米请求**并行**发出；按整点对齐合并，**只填空值、不覆盖小米已有数据** |
| `core/di/network/ApiModule.kt` | 注册 `ChinaHourlySupplementApi` |
| `feature/blocks/components/CurrentValueCard.kt` | **新增**：补数失败时显示「当前值」卡片，说明该数据源无逐时变化 |
| `PressureScreen` / `HumidityScreen` / `UvIndexScreen` / `VisibilityScreen` / `AirQualityScreen` | 无逐时序列时显示当前值，不再显示「暂无天气数据」 |

实测：手机直连 Open-Meteo 全字段请求 3/3 成功、约 1 秒（**此前认为的「被墙导致超时」并不成立**）。

### 2. 空气质量改接中国官方数据源

`weather/all` 同一份响应里就带着官方 AQI（中国环境监测总站 CNEMC）与逐时 AQI，无需第三方 API、无需 key。

| 文件 | 改动 |
|---|---|
| `core/model/sources/Source.kt` | `CHINA` 能力加 `AIR_QUALITY`、`ALERTS` |
| `core/model/domain/airquality/AirQuality.kt` | 新增 `reportedAqi` / `AirQualityHourly.aqi`；`getAqi()` 优先用源给的官方值；污染物缺失不再 `!!` 崩溃；等级判定改用国标分段 `0/50/100/150/200/300` |
| `core/network/sources/weather/china/json/ChinaForecastJson.kt` | 解析 `aqi`、`alerts`、逐时 `aqi` |
| `data/local/mapper/airquality/sources/china/ChinaAqiMapper.kt` | **新增**：CNEMC → 领域模型（CO 由 mg/m³ 换算为 µg/m³） |
| `ChinaRepository` | 实现 `airQualityCapability()`、`providesAirQuality = true` |
| `CurrentAirQualityEntity` / `HourlyAirQualityEntity` | 各加一列，**DB 60 → 61** + `AutoMigration` |
| `WeatherMasterDatabase.kt` | 新增 `ChinaSourceDefaultsSpec`：升级时把「天气源为 China」的位置的空气质量/预警源一并切到 China |
| `AirQualityHourlyCard` / `PollutantsHourlyCard` | 逐时污染物缺失时不再画该污染物卡片（原先 `value!!` 会崩） |

### 3. 天气预警接入官方源

| 文件 | 改动 |
|---|---|
| `data/local/mapper/alerts/sources/china/ChinaAlertsMapper.kt` | **新增**：气象台预警 → `Alert`（颜色等级映射到严重度） |
| `ChinaRepository` | 实现 `alertCapability()`、`providesAlerts = true` |

**去重**：小米会把同一条预警的多次发布（「继续发布」）都返回，`alertId` 不同但内容相同。按「类型+等级+标题」归并，只保留发布时间最新的一条。

### 4. 新增「首页显示体感温度」开关

| 文件 | 改动 |
|---|---|
| `core/prefs/AppPrefs.kt`、`AppPrefsState.kt` | 新增 `isFeelsLikeAsMain` 偏好 |
| `feature/main/ui/CurrentWeatherCard.kt` | 大号温度在「气温/体感」间切换，另一项显示在下方（两种布局都改） |
| `feature/settings/appearance/AppearanceScreen.kt` | 外观 → 天气 分组新增开关 |

### 5. 汉化补全

之前遗留的硬编码英文全部改为字符串资源：

- **首次启动引导页**（`IntroScreen.kt`）：标题、「启用定位」「搜索城市」「导入备份」及其加载态
- **许可页**（`LicenseScreen.kt`）：整页正文
- **日期格式选项**：`System default` → 「跟随系统」等 5 条
- **通知设置**：「预报通知」「预警通知」及说明 3 条
- **空气质量详情**：6 条污染物说明
- **露点等级**：Dry and comfortable / Comfortable / Sticky / Muggy / Uncomfortable
- **杂项**：预警页标题、`Unknown`、`Name` 占位符、`Requires API key`、「生效中的预警」、`API key` 占位符

### 6. 版本

`app/build.gradle.kts`：`versionName = 3.11.0-cn6`、`versionCode = 73`。
## 十三、3.11.0-cn7 增量修改（2026-12-07）

本轮修三个用户报告的故障：城市搜索只认英文、通知从不送达、桌面小组件不刷新。

### 1. 城市搜索支持中文

`OpenMeteoSearchApi.search()` 的 `append_to_response="count=10&language=en&format=json"` 把语言硬编码成英文。Open-Meteo 的地理编码索引按语言分区——实测同一个「太原」：`language=zh` 返回 3 条结果（太原 / 山西省 / 中国），`language=en` 返回空对象。这就是中文搜不到任何东西的直接原因。

| 文件 | 改动 |
|---|---|
| `core/network/sources/search/openmeteo/OpenMeteoSearchApi.kt` | 拆成 `name` / `count` / `language` / `format` 独立参数 |
| `core/network/sources/search/openmeteo/OpenMeteoSearchRepository.kt` | 含中日韩字符的查询用 `language=zh`，纯拉丁查询用 `en`；中文查询查空时回退英文索引（拼音仍可用） |
| `core/network/sources/search/china/ChinaSearchRepository.kt` | **新增**：走小米 `location/city/search?name=&locale=zh_cn`，这是 MIUI 自带天气用的城市库，中文查询最准，返回中文名 + 区县 + 省份 + 坐标 |
| `core/network/sources/search/china/json/ChinaCitySearchJson.kt` | **新增**：上面的响应模型 |
| `core/network/sources/weather/china/ChinaApi.kt` | 新增 `searchCity()`；`getLocationKey` / `getForecast` 的 `locale` 默认值 `en` → `zh_cn` |
| `core/model/sources/SearchSource.kt` | 新增 `CHINA("中国天气")`，会出现在搜索源选择面板里 |
| `data/provider/SearchRepositoryProvider.kt`、`core/di/search/SearchRepositoryModule.kt` | 注册新源 |
| `data/local/mapper/locations/LocationsMapper.kt` | `List<ChinaCitySearchJson>.toDomain()`，过滤掉海外同名（如「太原省, 越南」），省份从 affiliation 拆出 |
| `feature/search/SearchScreenViewModel.kt` | 中文输入优先走中国城市库，查不到再回落到用户选的源 |

### 2. 城市名 / 国家名变回中文

`NominatimApi.reverseGeocode()` 的 `accept-language` 同样硬编码 `"en"`，于是定位漂移超过 1 km 后，后台反查会把离线索引给出的中文名覆盖成 `Taiyuan`，国家名写成 `China`——首页标题就成了「小店区, China」。

| 文件 | 改动 |
|---|---|
| `core/network/sources/address/nominatim/NominatimApi.kt` | `accept-language` → `zh-CN,zh;q=0.9,en;q=0.5` |
| `data/repository/WeatherContextRepository.kt` | 国内坐标已有离线中文名时，不再让在线反查覆盖；新增 `localizeChinaLocationNames()`：逐个修复历史数据，纯 ASCII 的城市名用小米反查换成中文，纯 ASCII 的国家名改为「中国」 |
| `data/local/dao/weather/WeatherContextDao.kt` | 新增 `updateLocationNameAndCountry()` |
| `core/managers/LocationManager.kt` | 启动时后台跑一次上面的修复 |

### 3. 通知从来没有送达过

两个原因叠加：

1. `ScheduledNotification.onReceive()` 里直接 `CoroutineScope(Dispatchers.IO).launch { ... }` 就去拉天气，却**没有用 `goAsync()` 持有异步结果**。`onReceive` 一返回，系统就认为这个广播处理完了，进程随时可被回收，协程大概率跑不完，通知根本没机会发出。
2. `AlarmManager` 的闹钟**不跨重启**，且项目里声明了 `RECEIVE_BOOT_COMPLETED` 却没有任何接收器——重启一次就彻底没有了。

| 文件 | 改动 |
|---|---|
| `feature/notifications/scheduled/ScheduledNotification.kt` | 改用 `goAsync()` + `finally { finish() }`；重排前检查开关仍开着；标题改为中文「今天：/ 明天：」，并对 `daily` 长度不足做保护 |
| `feature/notifications/scheduled/NotificationScheduler.kt` | 精确闹钟被拒时回退到不精确闹钟（原先直接跳设置页，在非 Activity context 上会崩）；新增 `rescheduleAll()`，按用户已开启的项重新排程，并把手动选定的时间推进到下一个未来时刻（否则排的是过去时间，会立刻响一次） |
| `data/worker/BootReceiver.kt` | **新增**：`BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` / `QUICKBOOT_POWERON` 时恢复通知闹钟与小组件 Worker |
| `app/src/main/AndroidManifest.xml` | 注册 `BootReceiver`；`ScheduledNotification` 补 `android:exported="false"` |
| `MainActivity.kt` | 每次启动幂等地重排一次通知闹钟与小组件 Worker |

### 4. 桌面小组件不刷新

上游所有 widget 的 `appwidget-provider` 都**没有 `updatePeriodMillis`**，刷新完全依赖 `WeatherWorker`——而这个 Worker 只在用户手动打开「后台更新」时才会被排程（`AppPrefs` 里默认 `false`）。用户手机上 `dumpsys jobscheduler` 里确实没有这个周期任务，所以小组件放着永远不会变。

| 文件 | 改动 |
|---|---|
| `data/worker/widgets/WidgetUpdateWorker.kt` | **新增**：只负责拉默认城市天气并写回 widget，**不发任何通知**、不依赖「后台更新」开关 |
| `data/worker/widgets/WidgetUpdateScheduler.kt` | **新增**：15 分钟周期任务（WorkManager 允许的最小间隔），随小组件存在与否自动启停；另有 `refreshNow()` 一次性刷新 |
| `widgets/BaseWidgetReceiver.kt` | **新增**：统一在 `onEnabled` / `onUpdate` 时排程并立即刷新，`onDisabled` 时在最后一个小组件移除后取消 |
| `widgets/*/…Receiver.kt`（11 个） | 父类由 `GlanceAppWidgetReceiver` 改为 `BaseWidgetReceiver` |
| `res/xml*/**/*_info.xml`（12 个） | 补 `android:updatePeriodMillis="1800000"`，作为系统级兜底（30 分钟） |

### 5. 版本

`app/build.gradle.kts`：`versionName = 3.11.0-cn7`、`versionCode = 74`。数据库版本不变（61）。