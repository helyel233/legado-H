# 更新日志
LegadoH 项目地址：https://github.com/helyel233/legado-H  
Release 下载：https://github.com/helyel233/legado-H/releases

## LegadoH

**vH.3.15.2 · 2026/12/29**

- 设置体系精修：父子依赖与搜索回退协议、入口闭环与面包屑、7 个常规设置页层级统一
- AI / 备份 / 朗读配置页重构去重，控件统一与搜索索引接线

**vH.3.15.1 · 2026/12/28**

- 流畅度无损优化：封面滑屏去扫盘与内存分级回收、毛玻璃异步 GPU 加速、壁纸零主线程读盘
- 全仓 UI 主线程查库清扫与性能门禁扩展、Baseline Profile 覆盖扩展

**vH.3.15.0 · 2026/12/26**

- UI/UX 美学升级 Wave 1–4：光学玻璃、弹簧物理、4 档语义触觉、呼吸骨架
- 实体书脊与封面进度微轨、书架「在读焦点 Hero」、无界书详头图、阅读悬浮胶囊、听书氛围
- Bento 阅读仪表盘、3 套书摘海报模板、视觉设计规范

**vH.3.14.0 · 2026/12/24**

- 首页 11 项优化：隐藏书架书、模块快捷菜单、批量重试失败、继续阅读条、配置 JSON 导出导入
- 长按全网搜、孤儿源清理、缓存清空与鲜度、顶栏搜书过滤、来源角标、按集批量显隐

**vH.3.13.0 · 2026/12/23**

- 订阅模块 11 项优化：Atom/JSON Feed 解析、未读筛选、断点续读、连续切篇、阅读器排版
- 收藏搜索与 Markdown 导出、历史搜索删除、主 Tab 双模式聚合、OPML 与规则同步、扁平 Diff

**vH.3.12.0 · 2026/12/23**

- 阅读与书源 7 项功能：智能换源试读、书源四阶段诊断、书内搜索增强与书签导出
- 目录体检 + 单章换源、替换规则试跑沙盒、书源导入 Diff、跨源搜书筛选与慢源跳过

**vH.3.11.7 · 2026/12/21**

- 全链路性能优化：GlassPrefState 单点监听、AppConfig 热键缓存、Compose 稳定性与 Lazy key/contentType
- DateFormatPool 收口、Epub 正则预编译 LRU、Room v120 补五个索引
- 新增 check_ui_perf_hotspots 门禁，接入 CI

**vH.3.11.6 · 2026/12/21**

- 第二轮 UI 组件化：新增 5 类共享原语（Chip / TextField / SegmentedTabBar / 选择控件 / 底部操作栏）
- Checkbox / RadioButton / IconButton / 空态进度等统一走共享组件，4 项 M3 裸控件门禁清零

**vH.3.11.5 · 2026/12/20**

- UI 系统统一收口：新增描边 Token 与动态骨架密度
- 按钮 / 卡片 / 空态 / 弹窗 / 搜索框 / 独立工具页顶栏统一走共享组件
- 135 处硬编码描边清零，30 处裸弹窗迁 AppDialogFrame

**vH.3.11.4 · 2026/12/20**

- RSS 源卡片圆角统一取面板 panelRadius（缺省 12dp），点击波纹裁剪与卡片半径保持一致

**vH.3.11.3 · 2026/12/20**

- 描边统一内缩贴合圆角（UiCorner / SurfaceDrawable / 玻璃 Drawable），不再被圆角裁剪
- 顶栏 / 底栏作用域边框透明度透传到玻璃描边，去掉重复边框
- AppSurfaceShell 统一 Surface 绘制，ModernActionPopup 玻璃层不再叠第二层边框

**vH.3.11.2 · 2026/12/20**

- 修复玻璃与设置面板描边被圆角裁剪切掉半线宽的问题，改为内缩同心圆角
- 卡片统一用标准 Surface 圆角描边，修复四角错位

**vH.3.11.1 · 2026/12/19**

- 书源管理新增「未加入书架」内置筛选分组
- 书源 / 订阅源编辑页新增规则字段快捷定位栏
- 漫画图片下载接入书籍缓存并新增队列式预加载、已知宽高比占位
- 修复 WebDAV 备份恢复列表混入 manifest 文件、漫画缓存锁与预取切换等边界问题

**vH.3.10.17 · 2026/12/18**

- 新增 AppElevationTokens 四档阴影层级（2 / 4 / 8 / 14dp），13 个界面文件 38 处硬编码阴影收口，墨水屏与玻璃让位自动归零
- 玻璃材质统一：底栏 / 顶栏 / 阅读菜单 / 浮窗 / 侧边栏收口到 LiquidGlassSpec，补 E-Ink CLEAR 红线、低内存与 Android 12 及以下回退
- 新增 AppMotionTokens 过渡时长与缓动，14 个界面文件 84 处零散动效统一，墨水屏自动 0ms
- 新增阴影静态门禁（HARDCODED_SHADOW_DP）与 AppElevationTokens 单测

**vH.3.10.16 · 2026/12/17**

- 统一视觉规范落地：字号、圆角、颜色全部走主题 Token（AppTypography / UiCorner / ResolvedThemeTokens），新增视觉 Token 静态门禁并全仓清零
- 设置层级精简：发现与订阅、书架与评论缓存、存储与清理的设置合并到对应上级页面，旧入口自动跳转，不改变既有设置
- 新增 2 组单元测试锁定排版阶梯、密度缩放与 AI 主题色槽

**vH.3.10.15 · 2026/12/17**

- 阅读装饰中心改版：新增「视觉素材与模板」概览卡，按「正文与版式」「加载与分享」分组，条目带图标、当前值标签与说明
- 「发现与订阅」设置入口移到「外观与界面 › 界面布局与系统栏 › 结构」
- 发现页 RSS 源两列布局改为横向紧凑卡片，三列竖排标题最多 2 行

**vH.3.10.14 · 2026/12/16**

- 大字号适配：朗读、目录、搜索、书籍详情、配置列表、发现页等 63 处固定高度改为可随文字增高（`heightIn(min)`），系统字体调大后文字不再被截断
- 8dp 间距统一走 `CardGap` token；UI 布局巡检基线清零
- 书源导入分组改为可逐个开关，可一次选多个分组，筛选分组时不再把其他分组藏起来

**vH.3.10.13 · 2026/12/16**

- 修复书源 JS 里 `typeof result` 被识别成 object 的问题：注入的字符串 / 数字 / 布尔值恢复原始类型，依赖 `typeof` 判断的正文解析规则（如春色书阁）重新生效

**vH.3.10.12 · 2026/12/16**

- 修复对象型条目（JS 对象 / JSON 对象）的规则解析：字段键、`@js:`、`@Json:` 与多规则链都能取到值
- 图片 data URL 不再被二次解密；解密失败或产物非图片时回退原图；XML 报错文档不再被当 SVG
- 书籍详情并行刷新简介/封面；快速切换书籍时取消过期刷新，不串写上一本的数据
- 多窗口 / 悬浮小窗下阅读页顶部留白正确；导出文件名与 TXT 图片目录清洗非法字符
- 修复漫画坏图落盘、MPD 临时地址被持久化、删除主题后的孤儿背景图残留

**vH.3.10.11 · 2026/12/15**

- 换机恢复时云备份里的字体/封面/主题等分层资源不再被跳过；同名 backup.zip 取最新
- 清理旧版遗留的明文 AI key，备份也不再导出它；恢复失败回滚后配置立即重读
- 更新检查超时提示改为中文，超时时长适当放宽；快速检查更稳定
- 网页登录态不再被空 cookie 覆盖；发现页分类会随书源变量/登录状态更新
- 修正重定向章节链接基准；S3 导出大书改用流式校验，内存占用更低

**vH.3.10.10 · 2026/12/15**

- 主题编译结果按签名缓存复用，切换主题/壁纸/玻璃等设置时自动失效重算，减少重复编译
- 主界面 Tab 保活上限提升到 2（按 Tab 数自适应），切 Tab 更顺；系统低内存时自动回落到 1 个
- 本版仅性能优化，界面与操作方式不变

**vH.3.10.9 · 2026/12/14**

- 网络异常时不再清空已保存的 WebDAV / S3 凭证，失败只记日志、下次仍可用
- S3 凭据改为本机加密存储；备份文件加解密失败不再泄露明文
- 修复书源并发下互斥锁可能被覆盖、探索与订阅缓存被无效结果覆盖的问题
- 阅读目标 / 阅读排名小组件更新失败会记日志，不再静默失效
- 打开非 zip 格式的 EPUB 时不再整文件慢扫；调试悬浮球在页面切换后可正常显示
- 新装用户默认严格校验书源站 TLS 证书（已手动关闭过的用户不受影响）

**vH.3.10.8 · 2026/12/13**

- 探索页拆分视图壳与标签策略，底部玻璃采样与页面结构保持不变，翻页与筛选更稳
- 外观工作台拆为独立预览卡与工作室屏，纯逻辑（封面文件名、资源类型、字体标签、包摘要）单独成套并补单测
- 新增超大文件行数门禁，超过基线的文件会在 CI 直接拦下
- 本版不含新功能，页面外观与操作方式与 3.10.7 一致

**vH.3.10.7 · 2026/12/13**

- 修复漫画页加载失败时的重试按钮崩溃与圆角过大问题
- 修复听书歌词两侧缺少留白；漫画/听书/阅读相关按钮与开关统一使用兼容组件
- 阅读页搜索菜单、漫画重试等硬编码文案入库，随系统语言切换
- 清理若干无用引用，包体更干净

**vH.3.10.6 · 2026/12/11**

- RSS 经典宫格恢复长按弹出源操作菜单，菜单文案与旧版一致（置顶/禁用/删除）
- 源图标按书源 UA/请求头加载并自动裁切，加载失败回退默认订阅图标，滚动时不再重复加载
- 整张卡片短按进入文章列表，箭头不再单独可点

**vH.3.10.5 · 2026/12/11**

- XML→Compose 第 3 波全面落地：书源编辑/调试、搜索、书籍详情、导入、阅读记录、文件管理、替换规则等页面改 Compose，共减少 35 个布局与 16 个菜单
- 书籍详情支持横屏左右双栏，并按组件配置动态排序显隐；菜单动作与云备份/换源/目录分支完整保留
- 书源编辑改用统一 Compose 表单（6 个 Tab、67 个字段）与键盘工具条，切换 Tab 不再丢输入
- 导入页合并为统一 Compose 页面，多选态补齐底部安全区；阅读记录页与仪表盘、热力图保留原体验
- 管理页去掉重复的共享壳，主题/云容器等设置页打开更快；主页模块管理改 Compose 且返回时取消在途加载
- 新增 4 个状态/选择单测，工作台账同步记录

**vH.3.10.4 · 2026/12/09**

- 修复探索页 infoMap 读写失效：JS 类白名单漏了 InfoMap，导致书源脚本里的 infoMap.save()/infoMap['键'] 被拦截、下拉筛选与分类缓存自愈全部无效
- 补充对应单测：脚本既能读取绑定进来的 infoMap，也能把它标记为需落盘

**vH.3.10.3 · 2026/12/09**

- 修复探索页下拉筛选切换后不生效：选择变化会正确失效探索分类缓存并重新拉取
- 修复下拉当前值已不在选项里时显示与实际状态不一致
- 脚本没改分类版本时也会刷新，选择后立即保存筛选状态
- 登录后刷新视图同样失效分类缓存；两处脚本包裹解析合并为一份实现
- 新增 3 个单测覆盖上述逻辑

**vH.3.10.2 · 2026/12/09**

- 修复探索页刷新偶发崩溃：脚本回调改回主线程执行，弹窗关闭或页面销毁后不再刷新
- 修复探索分类刷新后可能刷错行（列表复用后按书源重新定位）
- 脚本动作与分类下拉切换后强制重新拉取书目，不再显示旧缓存；快速切换时取消上一次请求
- 书源脚本调用 refreshExplore 时正确失效探索分类缓存
- 清理发现弹窗中不再使用的旧控件代码

**vH.3.10.1 · 2026/12/09**

- 缓存管理、书架管理、搜索内容、RSS 列表/排序、阅读设置等页面全面改 Compose：删掉 21 个布局与 10 个菜单，操作与滚动更顺
- 内置阅读背景大图转 WebP，安装包更小；旧版本保存的 jpg 背景配置升级后自动回退到 webp，背景不会丢
- 只打包支持的语言资源，排除无用转码表与调试元数据，进一步减小体积
- 修复书源登录或变量变更后探索页仍显示旧分类
- 修复 482 条 lint 问题（含多处字符串占位符类型不符的潜在崩溃），并移除 lint 基线
- 新增合集拖放目标单测，更新探索缓存与 EPUB 加载相关测试

**vH.3.9.1 · 2026/12/07**

- JS 引擎升级为 HtmlUnit Rhino 5.3 离线版（minSdk 21 不变）：规则脚本兼容性更好，R8 混淆规则同步
- 书源 JS 库后台预热、整书换源时按章节标题迁移已有缓存，换源后不必重新抓取
- 移植 Legado_Max 的 6 项稳定性与性能修复（实体读写、音频播放、书源扩展与订阅导入等）
- 安全加固：外部打开应用时校验 file:// 私有目录与文本体积上限；主界面不再对外导出
- 公网中继唤醒锁改为按连接状态续期，断连立刻释放，避免长时间占用电量
- 探索页套件配置改后台加载并缓存，切换/返回不再卡顿；EPUB 加载文案长文本按行数正确截断
- 清理过期 lint 基线，修复评审气泡与 WebView 桥接单测

**vH.3.8.2 · 2026/12/06**

- 启动更快：预下载、字典预加载、云端进度下载延后 2 秒，避开首屏书架查询与封面解码高峰
- 每日维护改为启动后错峰一次并 24 小时节流，自动清理过期缓存、搜索记录、无效规则与回收站
- 内存压力下按级别回收图片缓存与探索页浏览数据，减少切后台被系统杀进程
- 云同步阅读进度区分「服务器没有进度」与「拉取失败」：只有远端更靠前才覆盖本地，失败留待下次重试，不再误判进度
- 探索页玻璃背景改为按配置签名复用，滑动时不再反复重算背景
- 清理 8 份已落地计划文档并更新开发说明链接

**vH.3.8.1 · 2026/12/06**

- 阅读页新增「返回跳转前位置」：目录/搜索跳转前记录锚点，可从阅读菜单或底部提示条一键返回，退出阅读自动清空（最多记 20 处）
- 书源导入支持分组选择：弹窗内可直接勾选已有/导入分组、过滤查找并批量全选，重进保留上次选择
- 书源管理新增重复书源检测：按域名与同名聚类，可一键清理冗余副本
- 修复内置浏览器网页文件上传无法选择文件；修复同名不同源书籍误用彼此阅读进度
- 中文断行逻辑改为可单测的纯函数；探索页列表分批渲染并缓存书源/分类，滑动与复用时不再串行卡顿或错行
- 新增 7 个纯 JVM 单测覆盖上述策略

**vH.3.7.3 · 2026/12/05**

- AppLog 与调试日志导出会隐藏密码、令牌等敏感信息
- 移除全局 Cronet TLS 绕过，WebView 与 WebSocket 改用平台证书校验
- 从书架移除在线书籍时同步清理其离线章节缓存
- 导入书源时过滤空或无效条目；连续导入会清理旧状态，不再显示过期结果

**vH.3.7.2 · 2026/12/05**

- 评论快照样式注入统一到 SnapshotStore 一套实现（删除轻量模板），并保留内联 data: 图片不被清洗掉
- 打开评论更快：内存缓存计量去掉字符串复制、样式统计与清理不再逐书查库、主线程样式校验不读盘
- 预取改用「保存时间 + 抓取引擎」判断：web 引擎的旧快照会重抓；前瞻预算在开跑前一次性统计，不再等抓到超额才停
- 修复 AI 任务唤醒锁不释放：改为 30 分钟超时续期，单个任务挂起不会让设备整夜不休眠
- 修复 WebView 回退快照在页面销毁后仍加载的问题

**vH.3.7.1 · 2026/12/05**

- 评论快照改为章节事件驱动前瞻预热：窗口最多 10 章，批次加入抖动、单章缓存预算；评论弹窗期间暂停派发
- 评论打开方式收敛为「联网优先」与「快照优先」：联网优先 2 秒超时回退本地并后台续载；续载按评论数 / 回复完整性门控，防止不完整页面覆盖完整快照
- 评论快照新增 1–30 天有效期设置；按单书 64MB / 600 条、全局 128MB 与内存 LRU 预算淘汰
- 评论页共享 CSS 按 host 独立原子保存并注入快照；缓存导出关闭时同时排除快照与共享样式
- 旧版纯离线打开选项迁移为快照优先；旧网页引擎快照按新判据刷新

**vH.3.6.2 · 2026/12/04**

- 书源登录框重做为自适应 flex 布局：按登录 UI 的宽度百分比与伸缩规则折行，50%+50%、1/3×3、25%×4 等同行按钮不再被误拆行
- 登录框顶栏改为紧凑图标按钮（确认 / 更多）并加分割线，标题空间更充足；弹窗加宽、内容区按屏幕高度限高
- 登录字段支持密码明文 / 掩码切换
- 删除已落地的 4 份计划文档并清理失效注释

**vH.3.6.1 · 2026/12/04**

- WebView JS 桥全部改为 token 门控（SourceBridge / CacheBridge），不再把书源对象与全局缓存对象直接暴露给网页
- 敏感凭据（WebDAV 密码、S3 密钥、AI Key、Web 服务口令）迁入独立加密存储并从系统备份排除，避免换机后解不开导致永久 401；旧键自动迁移
- 书源登录信息加密升级为 KeyStore AES-GCM（旧密文自动迁移）；Web 服务图片接口拒绝本地路径与 file:/content: 协议；HTTPS 连接改用平台默认信任链
- 删除 5 个遗留管理页（主题 / 顶栏 / 底栏 / 封面集合 / 智能分组规则，约 4600 行），功能由外观工作台与弹窗承接
- 修复：音频包导入改为先校验后事务替换（失败不丢库）、代理地址支持 IPv6 与账号含 @、图片缓存不再并发 recycle、ZIP 解压去掉可执行位、正文接口去掉 30 秒阻塞轮询
- 大字号下 4 处按钮/操作项不再被固定高度裁切；书单页注册 singleTop

**vH.3.6.0 · 2026/12/03**

- 常规底栏重做：标准模式接入四态材质、贴底布局与 12dp 阴影、顶部分割线，有壁纸时按圆角裁剪（只圆顶部、底边贴平）
- 标准模式底栏显示文字标签并跟随主题重算颜色，同时移除闪烁胶囊指示器
- 液态玻璃视图支持「仅顶部圆角」，着色器半径与裁剪半径分离，底栏贴底方角不再透壁纸
- 评论缓存新增「自动清理已读评论缓存」开关（默认开）：顺序阅读前进时清理 2 章之前的段评/章评快照，书评保留，跳章不触发
- 评论缓存红点由三层靶子改为单一实心点，绘制链路净减约 103 行

**vH.3.5.2 · 2026/12/01**

- 修复同名同作者书籍替换失败：`replace` 前临时改写旧书名释放唯一索引，保证新书插入与子行迁移顺序正确
- 修复 `upsertWithoutCascade` 并发冲突时的静默丢书：插入撞唯一索引且更新 0 行时回查，按 bookUrl 决定替换或补插
- 新增 BookDao 替换 / upsert 回归单测；UI 组件化收口方案升级 v4

**vH.3.5.1 · 2026/11/30**

- 资源包改为按字体 / 外观 / 背景与封面 / 可选大媒体分层备份，单层超 80MB 再拆独立包；每层独立去重，只重传变更层，并显示层进度与部分失败汇总
- 新增「备份大体积媒体资源」开关（默认关）；主包回退仍保留全量媒体，WebDAV 超限 / 413 给明确提示并可一键开启分层重试
- 云端与本地恢复按层展示名称与体积，支持多选多层 / 整组设备包；多设备先选设备，恢复确认新增「镜像覆盖」高级选项（默认合并，仅影响外观包与背景目录）
- S3 上传改流式 SHA-256 签名避免大文件整包入内存；分层包优先并排斥旧单包，陈旧包仅在全部层成功后按设备精确清理
- 多资源包恢复首个清目录、后续追加，单层失败记 warning；恢复提示列出实际恢复的层；层临时包隔离清理
- 新增 AssetLayer 单一真相源与单测，readMenuIcons 固定在外观层

**vH.3.4.1 · 2026/11/30**

- 备份设置页长按「备份」可仅备份参数包或仅备份资源包，单击仍为备份全部
- 恢复时自动识别参数包/资源包，资源包单独恢复不触发全量对账与重启；云端资源包支持跨桶定位
- S3/WebDAV 清理旧备份不再误删资源包，资源包匹配支持设备名三级候选
- 恢复前等待资源包打包落定，修复并发竞态；快照回滚时机与失败提示修正
- 一批单测补 appCtx 初始化，新增包类型路由与资源包匹配测试


- 云端备份下载（S3 / WebDAV）改原子写，中途失败不再留下半截文件或覆盖完好旧文件
- S3 列表分页加 200 页上限与重复 token 去重，WebDAV 跳过空 href 节点并正确关闭响应
- 下载文件名净化（去路径分隔符/NUL/`.`..），临时文件名加 URL 哈希隔离，防目录穿越与同名覆盖
- 自动任务：手动触发排队不丢弃，Android O+ 闹钟改用前台服务，闹钟调度统一收口
- jsLib 加载按 key 加锁防并发重复下载，校验 HTTP 状态、正确关响应并加 2MB 体积上限
- Web 服务无网络时显示「网络连接不可用」而非崩溃


- 评论/正文弹窗的主框架 JS 拦截加 15 秒超时回退，避免个别站点拦截停摆导致页面永久白屏
- 阅读、缓存、文件、笔记模板、顶栏包 5 条链路的报错提示统一分类与可重试判定，补齐日志落盘；取消不再被当成错误提示
- 搜索切「全部书源」补重搜、返回键先收键盘、加载圈改响应式；冷启动进阅读改为查完再入栈，消除书架闪屏
- 恢复备份成功提示补充「即将自动重启」；目录页、管理页、设置组件中纯图标按钮补无障碍标注
- 新增 UiErrorMapper 分类单测；UX 优化方案 v2 草案入库

**vH.3.3.2 · 2026/11/29**

- 首页模块去 Gateway：删除 HomepageModulesRepository / HomepageModulesGateway 与冗余 DTO，ViewModel 与构建器直接用 Room DAO 与实体；自定义集删除改为事务内级联
- 备份恢复三段式：文件与外观包在事务外、数据库恢复收进单个事务失败整库回滚、索引与偏好收口在最后；资源拷贝与 AES 解密移出事务，失败不再吞异常
- 依赖瘦身：移除 renderscript toolkit，缩放改用 createScaledBitmap、模糊固定软件 StackBlur，消除 Android 15+ 16KB 页 native 加载风险
- 壁纸模糊按半尺寸解码并按实际宽度等比缩放半径，内存与耗时减半且视觉等效
- Web 服务修复：静态资源 MIME 推断不再越界，路径拒绝 .. 穿越；HTTP 异常返回 404 / 500 真实状态码
- 并发与事务修复：阅读进度缓存去单例、预下载任务取消置空、MCP 会话与工具缓存线程安全、本地书目录与元数据同事务
- ReaderProvider 新增 book/progress/insert 接口；新增模糊半径与资产路径两个纯 JVM 单测

**vH.3.3.1 · 2026/11/28**

- 新增共享内容域玻璃背板协议 ContentBackdropHost：阅读页/书籍详情/朗读页实现宿主，通用 Compose 弹窗 AppDialogFrame 据此透出磨砂背板，solid/clear 档自动降级，bitmap 及时回收
- 抽取 captureViewBackdrop / buildContentGlassBackdrop 到玻璃子目录，统一裁切、缩放与模糊；阅读下载等设置弹窗拆分为独立 ReaderActionDialogs，MoreConfigDialog 与 ReaderComposeComponents 大幅瘦身
- 全仓 68 处旧 selector() 调用迁移为 ModernActionPopup / showComposeChoiceListDialog / showComposeConfirmDialog，覆盖 38 个页面与组件；旧 selector 六个重载标记 Deprecated

**vH.3.2.1 · 2026/11/27**

- 段评预热窗口跟随 preDownloadNum（上限 3 章，当前章优先），改用 CONFLATED 常驻调度避免翻章打断整轮预热，新增断网守卫不触发无效冷却
- 新增「纯快照」打开模式（阅读菜单与评论设置同步接入）：未命中本地快照时严格零联网并直接提示，保留后台预热
- 缓存优先后台刷新通过评论页内容门后自动切换并保留滚动位置，同时清洗回写快照；未过门回落更新横幅，JS 忙态超时安全回退并保护回复层
- 抽离纯 JVM 模式归一与切换编排单测，修复重建离线态丢失与按 key 去重过期刷新，清理死代码

**vH.3.1.2 · 2026/11/27**

- 壁纸取景重构：预览与渲染共用同一套边界计算，新增取景框（高亮框=实际显示区域、暗区=原图范围）与九宫格辅助线
- 缩放区间按模式独立（裁切/适应 100%–400%、等比例 50%–400%、平铺 25%–400%），旧配置越界自动钳制
- 拖动/缩放/方向键/偏移滑杆统一几何函数，所见即所得；方向已贴合时按钮与滑杆禁用并提示
- 平铺偏移按单元尺寸环绕，基准改为视口宽约 35%；切换模式重置为该模式默认变换
- 槽位列表预览重排：顶栏/底栏整宽预览，其余为行式缩略图并显示模式说明；删除过期架构文档

**vH.3.1.1 · 2026/11/27**

- 段评快照链路重写：新建 ReviewCache 表作唯一真相源，删除十余个旧组件与 REVIEW 缓存阶段，缓存链路只保留正文 / 媒体 / TTS
- 新增轻量模板日夜样式注入、指纹判定 SWR 重绘与本章 + 下一章窗口预取，抓拍改为直拉干净 DOM；段评设置项从 25 项精简到 4 项
- 主题壁纸变换：六槽（顶栏 / 底栏 / 欢迎页 / 全局背景 / 书籍详情 / 面板）各支持四种缩放与位移、日夜独立，包预设可导入导出并兼容旧配置
- 浏览器与评论链路收敛：离线评论入口与发评 / 图片代理移除，改模板渲染；圆角与表面绘制统一收口
- 测试与基线：移除对应已删实现的旧单测，新增缓存键 / 模板 / 预取策略三个定向测试

**vH.3.0.2 · 2026/11/26**

- 段评快照状态一致性：章节状态写入加锁，预热写回过滤已补齐的失败按钮，点击/刷新成功后增量清除失败记录
- 段评局部重试跳过已有完整快照的按钮；评论页短 HTML 壳页可继续渲染，无效 HTML 自动回退 URL 抓取
- 评论页抓拍补齐登录态 Cookie 与 UA 请求头，并对序列化 DOM 增加有效性校验
- 虚拟图与段评 TEXT 按钮不再计入正文离线图片完整性；书源 JS ClassShutter 收紧继承链访问
- 段评资源下载的头像/图片/字体要求默认关闭；本地构建跳过 lintVital（CI 单独跑）、worker 提至 6、启用构建缓存

**vH.3.0.1 · 2026/11/26**

- 朗读播放器用 Compose 重写：竖/横屏面板、沉浸/歌词/场景舞台、可拖拽胶囊与目录/定时/引擎面板，支持角色预览与按段落指定音色
- 书库云同步接入阅读页，可查看章节版本、下载/删除与会话状态；选区分享重做为图片预览生成
- EPUB 直读 Web 层拆分：资源拦截器支持 HEAD/Range 与失败日志限流，模板注入器独立
- 下载网关支持 HEAD 与 Range 断点续传、令牌校验与错误分级状态码
- 段评缓存重试清掉「取消并重试」死循环；Web 服务与 JS Bridge 全面令牌校验、ReaderProvider 加签名级权限
- 备份加密升级 PBKDF2+AES-256-GCM（兼容旧格式）；搜索索引 FTS4 转义与按书原子重建
- 清理大批死代码与冗余依赖，Rhino 改为 Maven 依赖，安装包更轻

**vH.2.0.2 · 2026/11/26**

- 修复段评快照重试：失败按钮精确记账，重试结果区分「开关关闭/书籍不支持/任务进行中/无可重试项」并给出对应提示
- 阅读页点击评论按钮优先命中当前章已缓存快照，未命中再走异步解析
- 资源完整性按类别开关判定，未被要求缓存的外部引用不再误判为部分成功、不再触发无谓重试
- 修复评论缓存消费循环重启后丢失异常保护、任务冲突误伤已完成单元；缓存管理页无状态章节改显「已预热」

**vH.2.0.1 · 2026/11/25**

- 外观体系升级到 2.0：配置职责拆分、日夜键单一注册表，玻璃运行时统一写入口，参数包编辑改用草稿快照实时预览，未确认的调参不再污染已生效配置
- 新增「区域材质档位」：书架/搜书/发现列表卡片可独立选择实底/透明/磨砂/玻璃，切换时不会残留旧玻璃效果
- 列表卡片表面色、边框、圆角与阴影统一由区域 Scope 解析；搜书预览浮层改用对话框边框色
- 探索玻璃大文件拆分，新增日夜键配对与 UI 空间基线两道门禁；六项静态检查全通过

**vH.1.40.1 · 2026/11/25**

- 参数包新增「材质氛围预设」快速切换：实底/透明/磨砂/玻璃 4 档一键套用，与底层渲染档位解耦
- 风格预设按日夜分别记忆，捕获/套用参数包区分日夜，修复日夜预设串档；手动调整后自动标记为「自定义」
- 新增预设状态键纳入备份与「恢复默认」，编辑器与外观中心实时显示当前预设摘要
- 补充开发经验文档，沉淀规则生效时序与改动/交付/发版纪律

## vH.1.39.1 · 2026/11/24

- 新增美术/封面资源独立备份包：字体/背景/头像/外观包/气泡包/标题包/封面等资源后台异步增量同步，主包保持轻量，未变更自动跳过
- 备份开关「资源独立备份」默认开启，设置页实时展示资源同步状态（检查/打包/上传/跳过/成功/失败）
- 恢复补全多表覆盖：书单/段评规则/朗读 BGM 与音源/阅读记录/AI 记忆/段评/插图/菜单按钮/首页模块/待审评论等，跨 ID 安全重映射避免断链
- 恢复防悬空引用：字体/背景偏好校验有效性，本地 UI 资源对账统一包 ID，异常自动回退或清除
- 补齐封面 HTML 模板/书源配置/插图/菜单图标/朗读音频/AI 图片目录备份，AI 密钥随包 AES 加解密


- 封面收藏分组匹配：按组名匹配集合封面（大小写/空格/扩展名/混合分隔符归一），mode/target/revision 单一真相源，落盘 200ms debounce + generation 防旧写覆盖
- 日夜分组封面双槽：CoverSlot 新增 day/nightGroupCoverPath，Codec 全链路接入，对称回退（本槽→对槽→旧 groupCoverPath）保持旧包兼容
- 洗牌种子持久化：新增 coverCollectionShuffleSeeds 键，同步纳入备份/恢复白名单，收藏洗牌状态不丢
- 包激活后异步预加载收藏分配，减少首屏封面空窗
- 包作用域三档 groups/books/both（applyTarget 字段 + 三出口写入 + 兼容旧包），美术包默认封面不再回填
- eInk 渲染降级开关从外观中心迁到「我的」页独立开关，统一 eInkMode 布尔键 + themeMode=="3" 兼容
- 新增/扩充封面匹配与包作用域测试；五项静态门禁全通过，编译验证通过

**vH.1.37.1 · 2026/11/23**

- 段评快照持久化：落盘/内存LruCache/资源blob/目录索引四层收口，清书缓存联动失效，段评角标主题色+对比描边
- 字体预览体系：FontPreviewSupport（魔数/SFNT name 表校验 + 三协议解析 + 双层有界缓存异步解码）+ 实时排版卡/候选选择器，Typeface 缓存统一（MAX=8）
- 封面槽位包：PreferKey 新增 6 键，UnifiedPackage 新增 COVER_SLOT 第三轨，备份导出/恢复含 active_prefs.json，锁定键决定覆盖优先级
- 阅读加载稳定性：ChapterFetchCoordinator 单飞真相源 + BookSessionLoadCoordinator（30s TTL handoff）+ 布局漂移/陈旧请求哨兵 + ChapterLoadGuard 三态判定
- 翻页：PageTurnPrewarmPolicy 六条件门控 + FloatPageScroller 浮点滚动消累积误差 + generation 防过期回调，DoublePageSimulation 迁 CanvasRecorder 降内存
- 排版引擎：TypographyJustification 纯函数两端对齐 + 标点分级压缩，特殊字符单一真相源，TextLine 自定义列回退 + 细描边快速路径
- 缓存治理：ACache key 改 sha256 + 双文件名迁移，memoryDeadlines 单一真相源 + 精确驱逐，DiffUtil 真正启用（5 个 Adapter 接入），AnalyzeRule 缓存双检锁
- 主界面 ViewPager→ViewPager2 + 稳定 ID/DiffUtil，tab ID 三处注册表单一真相源，删除 MainFragmentInterface
- 朗读协调器并发安全化、玻璃位置追踪 N 行共享单监听器（渲染管线未动）、封面 fallback 描边色双轨同步
- 新增 60+ 纯逻辑单测类；五项静态门禁全通过，编译检查通过

**vH.1.36.2 · 2026/11/22**

- 修复主题模式/eInk 多入口状态不同步：AppConfig 新增统一入口 setThemeModeSelection + resolveDisplayThemeMode，切日/夜/跟随系统时一次提交同步 themeMode+eInkMode+lastNonEInkThemeMode
- 外观中心移除重复的主题模式段控件，只保留独立正交 eInk 开关；我的页改经统一入口切换并同时监听 themeMode/eInkMode 刷新
- eInk 开关切换时同步刷新美术/参数包日夜槽（仅日夜真变化时），避免编辑到错误槽
- 移除 4 个不再引用的外观工作台字符串；新增 ThemeModeEInkSyncTest(3例)覆盖三向同步路径；五项静态门禁全通过

- 聚合主页 SWR 缓存 HomepageCacheStore：10分钟新鲜窗+7天磁盘上限，复用发现页512KB单行上限+SearchBook字段裁剪防 CursorWindow 溢出，模块/榜单分键+LRU 索引
- 首页模块并发调度器 HomepageLoadScheduler：全局并发上限3、同源串行防限流，三级优先级(首屏>预加载>SWR刷新)按可见性动态升降
- 模块构建器 HomepageModuleBuilder：书源/RSS 分类与榜单构建、配置同步与自动布置收敛为纯函数+明确结果类型
- 首页结构重构：HomepageViewModel 分层收敛、排名 tab 状态独立化；移除独立分类选择 Sheet 内联进模块管理；新增缓存/调度/tab 三个定向测试类(20例)
- 美术包编辑器统一调色盘：新增纯JVM ColorPaletteHelper(HEX/ARGB解析、RGB↔HSV、18色系×10色阶+中性色、对比色) + ColorPalettePickerDialog(预设色板+SV面板/色相滑条/HEX双向取色)，12个颜色字段+玻璃描边色接入，默认只改当前日夜槽、可勾选同步双槽，修此前日夜同值覆盖
- 美术包编辑器接入调色盘 feat 已先行提交；五项静态门禁全通过

- UI 架构 v4 基础层：新增统一包仓库 PackageIoKernel(原子写+ZIP安全解压)、UnifiedPackageCodec/manifest(schemaVersion=1+unknownFields透传)、LegacyPackageMigrator 旧包静默拆解为美术/参数双包
- 级联 Scope Token：ThemeTokenCompiler 全局+4 Scope(顶层/底栏/书架卡片/弹窗)级联派生+密度缩放，8 路显式接线
- 快照转场：WindowSnapshotTransitionController(PixelCopy+输入拦截+首帧门控+600ms兜底+墨水屏0ms直切)包裹 recreate
- v4.1 双槽激活：美术包/参数包 activeDay/Night 四槽键 + current* 兼容读；AppearanceKitActivity 重写双槽管理+回滚面板
- CoW 增量包：子包只存增量、overlay→base 解析、导出物化自包含 ZIP；新增四类包编辑对话框，草稿局部态单一 onSave 出口
- eInk 独立轴：eInkMode 独立布尔键 + lastNonEInkThemeMode 记忆，themeMode==3 仅升级兼容回退
- P0 性能：UiPerfMetrics 基线度量、壁纸异步预解码+模糊 LruCache、全树字体递归优化、玻璃定时器收敛为布局稳定一次性监听
- 备份恢复收口：Backup/Restore/RestoreSnapshot/UiPackageBackup 接入统一包仓库；安全红线——Kill Switch 单一写入、墨水屏三层熔断、禁跨 Window 隐式继承、下线四个旧管理 Activity

- UI 空间 token 契约：新增 AppLayoutTokens 统一页面/卡片/行高/控件空间度量 + 同心内边距公式，替换散落裸 dp
- L3 内嵌控件底色派生：SurfaceHierarchyDerivation 新增 deriveL3ControlColor(日间提亮/近白保底/深色微提/玻璃 alpha 补正/墨水屏纯白) + 同心内边距纯函数；LocalMiuixContainerSurfaceColor 容器色作用域，仅控件与宿主同色时才派生避免重复描边
- 第四轮 UI 布局打磨：统一 12dp 外边距基准、列表项间距 4→8dp、设置行高 56dp、底栏 Spacer 按实测高度自适应替代硬编码 116dp、主题项样式收口
- 新增 UI 空间契约巡检脚本 check_ui_layout_tokens.py(report-only)
- 新增 6 个 L3/间距纯逻辑单测(65 例全绿)，五门禁(glass/设置映射/Compose 覆盖/r58/UI 空间巡检)全 PASS

**vH.1.33.1 · 2026/11/20**

- UI 配置重构：外观方案管理升级为「外观中心」(重命名/覆盖保存/删除/六槽位跳转/判脏提示)，新增阅读装饰中心 + 界面布局与系统栏两中心，我的页分组改「阅读体验/外观与界面」
- 设置搜索路由化：搜索结果可直达独立管理页(不止二级配置页)，10 个管理页白名单守卫防止搜索注入任意 Activity，管理页自述标题/摘要/别名
- UI 架构 v3 一体化工作台：Compose 控件/统一顶栏/编辑弹窗 Compose 化，外观中心单一写入路径 + 亮暗模式切换 + 材质直调卡(拖动期零写入)
- UI 架构 v2 方案 B：单一色彩数据源 + 上游 L1/L2 同色相派生 + 布局权限归位，顶/底栏包剥离越界布局，新增三个全局顶栏开关(旧行为一次性迁移不覆盖用户选择)
- 玻璃签名单一真相源 + 批量事务基建 + 66 个 Compose 页面接统一主题；新增 Compose 覆盖率门禁(136/136)
- 四门禁(glass 治理/设置映射/Compose 覆盖/r58 资源)全 PASS，新增多组纯逻辑单测

**vH.1.32.1 · 2026/11/19**

- 阅读页顶栏接入悬浮圆角 chrome：ReadMenu 顶部菜单圆角半径+内边距走 TopBarChromeSpec，悬浮态圆角 Surface 卡片包住标题栏+操作栏、玻璃矩形贴边不因圆角下推；状态栏图标极性跟正文走(普通书取 pageStatusIconDark、EPUB 星空模板强制浅色)，非悬浮逐值不变
- 书籍详情页玻璃底图重构：废弃逐卡截图+后台裁剪，改整页共享单图+绘制期按实时屏幕坐标采样+GPU 硬件模糊，材质与加载时机彻底解耦，从根消除材质跳变；采样/模糊/shader/材质参数全部复用单一实现
- 详情页卡片材质确定性收敛：终图加载期间禁截图防烧进占位封面色、重铺移到布局完成后、顶栏玻璃几何走 chrome 单一真相源、loadBlur 加 dontAnimate 消除 crossfade 跳变
- CLEAR 档 Compose 卡面 alpha/描边同 CLASSIC 口径
- 新增 ReadMenuStatusBarTest 等真值表单测，glass 治理与设置映射门禁 PASS

**vH.1.31.1 · 2026/11/18**

- 新功能「悬浮圆角顶栏」：顶栏包 opt-in 独立布尔 floatingChrome(不由圆角反推、存量零变化)，新增 TopBarChromeSpec 纯函数几何层(半径/悬浮态各自单一来源、从半径推导悬浮内边距)、TitleBar/MainTopBarView 接线悬浮卡片表面+系统栏 inset 重算、设置页开关、半径进玻璃签名
- 手动备份完成提醒：前台弹对话框/后台发通知，只服务手动备份不打扰自动备份
- 玻璃材质收拢为 AGSL 单管线：删除旧手绘磨砂 GlassFrostDrawable/GlassFrostSpec，仅保留壳层取色纯函数到 GlassSurfacePalette
- 登录弹窗/书源编辑页/更多设置弹窗/管理脚手架等页面玻璃化收口
- CI 新增玻璃位运算治理门禁 check_glass_governance.py + docs/change-safety.md 改动纪律文档
- 新增 TopBarChromeSpecTest 14 例 + TitleBarChromeSurfaceTest 7 例 + TopBarConfigFloatingChromePersistenceTest 3 例

**vH.1.30.2 · 2026/11/17**

- 备份补齐 UI 美术资产包导出：主题包/底栏图标包/顶栏包/封面集合此前备份端从未导出、恢复端却能还原，换机时静默丢失；新增 UiPackageBackup 统一目录名常量 + 目录过滤 + 复制，Backup 导出与 zip 打包白名单补齐四类目录，Restore/RestoreSnapshot 改引同一常量
- 修复「内容被铺进状态栏」全局根因：新增全局开关「覆盖状态栏」overlapStatusBar，decorFit 与 LAYOUT_FULLSCREEN 严格同向；新增 applyGlobalStatusBarInset() 应对 targetSdk 36 强制 edge-to-edge；状态栏不再取半透明色、壁纸不再透进状态栏
- 仓库治理：确立 main 唯一主线、冻结 v5 分支；删除失效 stale.yml 与废弃分支的 CircleCI 配置
- 工具：新增 architecture_guide.py 从源码实时生成新人导读；新增 UiPackageBackupTest 5 例

**vH.1.30.1 · 2026/11/16**

- 材质样式新增「透明无玻璃(clear)」第四档(solid/clear/glass/frosted)：取主题表面色+固定 0.86 半透明，能透背后但不模糊不折射无色散、不受强度/墨水屏/低内存影响；原「无玻璃」改「不透明无玻璃」
- 磨砂与液态玻璃 drawable 化：GlassFrostSpec(纯函数算壳层/边缘/色散/表面色) + GlassFrostDrawable(磨砂底图+壳渐变+边缘高光+圆角 outline) + GlassLiquidBackdropDrawable(液态底图+壳渐变)，材质收拢为共享 drawable
- 书籍详情页玻璃：BookInfoActivity 接 BookInfoBackdropSurface(封面底图采集/降采样 + 标题栏/阅读按钮/分区卡五类背景) 与 BookInfoComposeGlass(Compose 侧 alpha/描边判定)，壁纸域玻璃、无背景图/墨水屏回实底
- 搜索栏收口：SearchView 玻璃背景改 wallpaperGlassSignature 签名缓存 + glassDomain 显式采样域；clear 档铺半透明壳、无玻璃档先判否回实底药丸
- RSS 收藏「分组」菜单从平台子菜单改 ModernActionPopup(玻璃相位)，与全 App 浮层口径一致
- 修「预设/自定义」误判：设置页胶囊原用「强度==预设固定值」反推，被底栏主题包启动时覆盖强度(70→60)必然误判；新增独立状态键 glassPresetMatched(选档 true、拖滑杆 false)彻底解耦
- 新增 BookInfoBackdropSurfaceTest(13)+GlassFrostSpecTest(8)+BookInfoComposeGlassTest(6)+ReaderPanelGlassTest(2)，LiquidGlassSpecTest/GlassSurfaceModeTest/ExploreGlassHardwareBlurTest +4，glass+widget 单测全绿，check_settings_mapping 仍 PASS，仅新增 1 个展示状态键

**vH.1.29.1 · 2026/11/12**

- 全 App 玻璃材质接入深化(P5 之后)：首页模块卡片/榜单壳接玻璃+重铺(resurface)机制(壁纸/档位变化按签名增量重铺不重建、HomepageResurfaceWiring/GlassResurface 锁装配与重铺时机)、设置配置页根背景透壁纸(AppearanceKit/ThemeManage/BookInfoManage/CoverCollection/Bubble/LibraryContainer/Relay/S3/AdvancedTip/AdvancedTitle/ComposeSetting/SettingSpec/CoverHtml 等分区卡与顶栏接 GlassPanel(WALLPAPER))、RSS 分类标签(RssTabsGlass 纯函数 tabsGlassRelayoutRequired 锁重铺)+文章行逐行玻璃(BaseRssArticlesAdapter/RowScope/RssArticlesAdapter3/RssSortActivity)、阅读页更多设置对话框(MoreConfigDialog+ReaderDialogWindow 窗口级玻璃)、缓存管理(CacheManageScreen/CacheBookCard/BookCacheExportScreen)与书签页(AllBookmarkScreen)卡片玻璃、书架(BooksFragment/BookshelfFragment2/ComposeItems/TagManage)壁纸域玻璃；顶栏自动玻璃化收口(透明档+非墨水屏+有可用背景图+祖先非不透明自动判定、30 例单测锁自动玻璃/回退/让位优先级)、ModernActionPopup 重铺/释放收口；签名驱动重铺(GlassViewBackground 新、applyWallpaperGlassBackground 扩展+glassSignatureWithWallpaper/wallpaperGlassSignature 纯函数)；修重铺时机与回退(关闭/切页/无源释放位置追踪器)、让位优先级(玻璃未激活面板保持实底)、StackBlur 透明通道色偏；新增约 104 例纯 JVM 单测(glass/widget/homepage/rss 包)+LiquidGlassSpecTest +3、glass+widget+homepage+rss 单测全绿，check_settings_mapping 仍 PASS，不新增偏好键

**vH.1.28.1 · 2026/11/11**

- 全 App 玻璃材质接入 P5：把壁纸域玻璃从已有宿主扩展到设置/About 根背景与分区卡、ConfigActivity 顶栏、目录页(搜索框/三标签/底部跳转条/空状态卡/章节行)、共享 TitleBar 显式 opt-in(17 个二级页调用点)、页面内卡片壳 GlassSurfaceCard、Compose 弹窗统一宿主 AppDialogFrame(46 点)与 View 弹窗入口(BaseDialogFragment/AndroidAlertBuilder)、独立卡片式弹窗、AppManagementCard 玻璃分支接管管理列表行(书源/订阅源/规则/词典/TXT目录/定时任务/书架标签)；不新增偏好键。设置/About/目录页/各类二级页根背景在背景图可用且非墨水屏时透出壁纸、分区卡与顶栏接 GlassPanel(WALLPAPER)；ConfigActivity.ConfigTopBar 覆盖约 20 个二级页(贴边矩形圆角0)；TitleBar 新增 applyWallpaperGlass 显式 opt-in(纯函数 titleBarWantsWallpaperGlass 5 例单测锁真值表)仅透明档+非墨水屏+确有可用背景图时换玻璃、17 调用点(首批 4+第五批 13)；GlassSurfaceCard 命中玻璃用 GlassPanel 垫底+LegadoMiuixCard 透明让位、未命中原样实底；AppDialogFrame/BaseDialogFragment/AndroidAlertBuilder 三处统一入口让弹窗整体玻璃化(判定 dialogGlassAllowed、壁纸不可见页弹窗保持实底)、WaitDialog/BackupProgressDialog/NumberPickerDialog/SourceSelectDialog/BookshelfConfigDialog 改 GlassSurfaceCard；GlassSurface 新增 dialogGlassAllowed/pageGlassAllowed 同源判定、采样前提上提 BaseActivity.showsWallpaperBehindContent(音频/视频/书籍详情三页覆盖 false 防采到看不见的壁纸)。新增 TitleBarGlassTest 5 例+LiquidGlassSpecTest +2 例、glass+widget 单测全绿，check_settings_mapping 仍 PASS；真机(vivo V2417A Android16)已核验目录/配置页顶栏/弹窗/卡片透壁纸，部分顶栏黑色壁纸不明显、书源管理卡片与列表行滚动待补

**vH.1.27.1 · 2026/11/11**

- 全 App 玻璃材质接入 P3 顶部菜单 + P4 面板与弹层：液态玻璃/硬件高斯/实底壳四档降级管线从发现页+底栏+顶栏扩展到阅读页(顶/底菜单、搜索菜单、漫画菜单、AI 浮窗与章节摘要浮窗)、订阅页(顶部浮层+订阅源卡片+RSS 阅读标题栏)、共享搜索栏、主界面侧边导航面板、统一弹层宿主 ModernActionPopup；内容域复用顶栏同款 StableLiquidGlassView+兄弟子树采样(selfOrAncestorContains 守卫)、壁纸域复用 GlassSurface.rowBackground/panelBackground 同源 drawable，顶栏 TopBarGlassSpec 收拢为跨包 LiquidGlassSpec 单一来源、不新增偏好键。阅读页底部菜单修真机两处：LayoutParams(0,0) 致玻璃层 0×0 空绘制(定位时同步目标尺寸并 EXACTLY 测量、glassPanelFillYielded 让位纪律)、导航栏区域够不到(decor 在导航栏上方，玻璃激活且非分屏时窗口切 edge-to-edge 由真实磨砂覆盖)。「我的」页/全库搜索页原铺不透明页色盖住壁纸(错误管线)改为背景图可用且非墨水屏时页面透明(glassPageBackgroundColor)。订阅页顶栏 MainTopBarView 同型控件此前从未接线已补齐(fl_rss_content 兄弟子树采样、Web 渲染/空态/列表切换后重算)。让出底色纪律统一为纯函数 glassPanelFillYielded/sidebarGlassFillYielded/overlayGlassFillYielded(量到有效尺寸才转透明、链路失败不出透明空面板)，绑定时机=菜单/面板/抽屉可见期(阅读不付每帧整树录制)。贴边全宽矩形玻璃 setCornerRadius(0) 避免屏幕顶角挖缺口、控制条/药丸取控件半径。共享搜索栏 SearchView 背景解析收进控件内部(updateSearchBackground)、显式 glassDomain(默认 PANEL 由各宿主 applyGlassDomain 声明壁纸域)、已接入 RSS/发现/我的/搜索/导入/搜索内容/书架管理/各类调试页等 12+ 宿主，弹窗窗口与已改 Compose 顶栏的源管理页明确排除。单测新增 LiquidGlassSpecTest 40 例、玻璃相关合计 159 例全绿，check_settings_mapping 仍 PASS。本环境无真机/GPU，各新接入面的真机观感(尤其漫画菜单/AI 浮窗/订阅卡片在壁纸底与纯色底差异、阅读页 edge-to-edge 后导航栏磨砂、SearchView 各宿主透明前提)仍需真机复核

**vH.1.26.1 · 2026/11/10**

- 全 App 玻璃材质统一接入：新增 ui/glass 跨页面入口（GlassSamplingDomain 显式采样域 WALLPAPER/PANEL/CONTENT + glassBackdropSource 纯函数表，结构上堵死「面板内折射用户看不见的壁纸」「行内录制 View 子树」两类错误管线；GlassSurface drawable 入口对非壁纸域返回 null；GlassPanel 提供 Compose AndroidView 桥）。接入点：主界面侧边导航面板（液态玻璃+描边，自定义侧边背景图时自动不接）、阅读页菜单顶部/底部玻璃（兄弟子树采样、显式测量纪律）、ModernActionPopup 覆盖式弹层（玻璃层后挂、尺寸回填后才让底色）、书架选择模式 SelectActionBar、书库搜索页/「我的」页/设置规格页等 Compose 页面根背景（背景图可用时透出壁纸，玻璃采样源才真实）。三处「让位纪律」纯函数统一（glassPanelFillYielded/sidebarGlassFillYielded/overlayGlassFillYielded）：玻璃层拿到有效几何前不透明面板不让底色，杜绝透明空面板一帧闪现。设置页新增同源实时预览（壁纸底上并排书源名行与底栏药丸，走与生产完全相同的入口与降级判定 ExploreGlassPreviewPipeline），预设选择改为坐标化（选档即回写各倍率键、偏离后显示「自定义」）。材质口径收拢：四个倍率滑杆（模糊/着色/壳层/描边）改为全局单一来源，GlassMaterialPreset.current() 同一输出喂给底栏/顶栏/发现页行；预设参数按四条可见维度拉开透明与磨砂差异（模糊 3–6dp vs 20–32dp、白色着色 0.004–0.014 vs 0.18–0.28、色散 0.24–0.36 vs 0.04–0.08、折射几何高 24–36dp/偏 46–72dp vs 高 12–15dp/偏 20–32dp），不新增偏好键；「重置发现页玻璃」只清发现页键+底栏两个强度键，不再误清其他页面偏好。修复：①RowGlassLiquidRenderer.ensureNodePosition 补上 RenderNode 尺寸定位（beginRecording 不设包围盒、空包围盒下 drawRenderNode 静默不画，液态行首帧即正确出图）；②RecyclerView change 动画用 translation 移动 item 不触发 layout/scroll 回调导致玻璃行与壁纸错位，新增 GlassPositionTracker 在 OnPreDrawListener 逐帧比对屏幕坐标、位置变化即重采样；③MainActivity 侧边导航玻璃两处 View.setForeground（API 23+）在 minSdk 21 上无守卫、切页即 NoSuchMethodError 崩溃，均已加 Build.VERSION.SDK_INT >= M 守卫（描边只在玻璃激活 API 33+ 时设置，低版本跳过清理即可）。单测新增 4 个纯 JVM 文件（GlassSamplingDomainTest/GlassSurfaceAvailabilityTest/LiquidGlassSpecTest/ExploreGlassPreviewPipelineTest），与既有玻璃测试合计 119 例全绿；移除随 rim 叠加层退役的 RowRimSpectrum 及其测试。本环境无法真机/GPU 观感验证，侧栏/阅读页菜单/弹层等新接入点在各档材质与 API 33+/31+/<31 的观感、侧栏描边与让位纪律的实机表现仍需真机复核

**vH.1.25.11 · 2026/11/09**

- 修复发现页书源名行液态玻璃「同一档参数却比底栏更白、更厚」的观感不一致：根因是 1.25.10 把着色器 tintAlpha 钉成 0、改由行内额外 tintPaint 层负责（再叠行可见度增益，等于双重上色），且采样源用已预模糊的 blurred 位图（GPU 不再模糊、但主题背景模糊偏好仍二次作用，等于双重模糊）。本版让液态路径与底栏逐层 1:1：①tint 交还着色器——RowGlassLiquidUniforms 新增 tintAlpha 取该档预设 tintAlpha 经 tint 滑杆缩放，删除 ROW_LIQUID_TINT_ALPHA，液态成功时不再画行内 tintPaint。②模糊改 GPU 真高斯——采样源改用未预模糊的 GlassBackdrop.raw，RenderEffect 改为 createChainEffect(createRuntimeShaderEffect, createBlurEffect)（先着色器后模糊，与底栏库顺序一致），sigma=blurDp×density、上限沿用 HARDWARE_BLUR_MAX_PX；raw 不可用时退回 blurred 且 sigma=0 避免双重模糊；effect 以 shader 实例+位图+sigma(0.01 容差)为缓存键，静止帧只重录一条 drawRect。③叠加层按路径让位——新增纯函数 rowGlassOverlayPlan：液态成功时 tint/rim/A1 拟液态三层全部不画（画面=着色器含 tint+shell 渐变+描边，与底栏逐层一致），未成功时按原静态逻辑兜底；shell 三色与描边 alpha 也按路径取值（液态取 liquidStyle、静态取行标定后的 render），shellShader 缓存键纳入三色 alpha，描边每帧重设并记入 activeStrokeAlpha 供 setAlpha 联动。④口径收敛：新增 RowGlassLiquidStyle 与纯函数 rowGlassLiquidStyle(预设×四倍率滑杆，不乘 ROW_TINT/SHELL/RIM_GAIN，滑杆 100 时与底栏逐值相等，描边上限 0.42 与底栏 shellAlphas().stroke 一致)；GlassMaterialPreset 新增 scalePercent(0~200 钳制)/scaled，scaledGlassParam 改为委托 scalePercent；rowLiquidUniforms 入参改为 RowGlassLiquidStyle，圆角钳到行高一半（与 effectiveShaderCornerRadius 同口径），offset 与材质量统一在 applyUniforms 写入、签名纳入 tintAlpha。静态降级管线(API<33)保持原样，行可见度标定只服务于它。单测：RowGlassLiquidSpecTest 27→32 例（默认滑杆 9 项逐值 1:1、四滑杆只缩放各自维度、描边上限、圆角钳制、签名随 tint 变化、液态成功三层让位），新增 GlassSurfaceScaleTest 5 例（100% 恒等/各维度独立/0% 关闭/越界钳制/scalePercent 契约）。本环境无法真机/GPU 观感验证，液态行与底栏逐值 1:1 后的实际观感（尤其浅深色壁纸下的 tint 与模糊强度）仍需真机复核

**vH.1.25.10 · 2026/11/07**

- 发现页书源名行接入液态玻璃观感(API 33+ 真折射+色散)：从依赖 com.qmdeve.liquidglass:core:1.0.3 的 AAR 内复制 AGSL 到 res/raw/glass_row_liquid.agsl(保留上游 MIT 版权头并追加本项目改动说明、着色器数学逐字节未改、来源与许可见 docs/third-party/AndroidLiquidGlassView-MIT.md)，由新增 RowGlassLiquidRenderer 用 RuntimeShader + RenderEffect.createRuntimeShaderEffect 自行驱动，内容源是仓库已有的降采样壁纸位图 GlassBackdrop.blurred(IO 线程构建、按 key 缓存、不新增 Bitmap、无 GPU→CPU 回读、不每帧 upload)，按行在窗口中的位置平移采样矩阵；玻璃层之外的 tint/shell 三色渐变/rim 边光/描边一行未改，只在 FrostedGlassDrawable.draw() 里替换「画玻璃层」那一笔。折射强度按行高标定不沿用底栏全参数：底栏是 56dp 高的 pill、预设折射高 22~34dp 约等于半高，行只有 32~40dp 高直接套用会让整行落进 7-taps 折射带(整行被拉花+满负荷取样)，新增纯函数 rowRefractionBandPx(min(预设, 0.42×行高)、0.42 与 StableLiquidGlassView.effectiveRefractionHeight 的 pixelSafePill 口径一致)与 rowRefractionAmountPx(≤1.6×带宽)，cornerRadii/depthEffect=0.3/chromaMultiplier=1/contrast=0/whitePoint=0 与底栏逐值对齐，着色器 tintAlpha 恒传 0(白色着色仍由既有 tintPaint 负责、避免双重上色)。API<33 拟液态兜底(方案 A1)：新增纯函数 RowRimSpectrum/rowChromaEdgeColors，在既有 rim 层之上叠加顶部高光带、底部厚度内阴影与两侧色散彩边(亚像素错位 ≤1px、颜色由全局描边色做饱和度/亮度偏移、浅深色主题都不过曝)，强度只由预设 dispersion 派生故透明玻璃档明显强于磨砂档、未引入第二套档位系数表，既有模糊公式与 ROW_*GAIN 口径零改动。顶栏液态玻璃启用：MainTopBarView.setBackdropBlur 自 1.25.7 已参数化但两个宿主一直传 null(玻璃层恒 GONE)，本版在覆盖式布局下真正启用——发现页传 fl_discover_books、书架页传 view_pager_bookshelf；关键约束是采样源必须是顶栏的兄弟子树，顶栏在 content_container→view_pager_main→fragment_explore→ll_modern_discovery 之内，把这些祖先(包括文档里一度写过的 swipe_refresh_layout，top_bar 也在它内部)当采样源会复现 1.25.8 同类 native 崩溃，setBackdropBlur 内用 LiquidGlassSourceGuard.selfOrAncestorContains 同一份守卫再拦一次、非法源直接按 null 处理；classic 布局与 API<33 保持 null(非覆盖布局兜底、观感不变)。四级降级矩阵(纯函数 rowLiquidCapability/rowLiquidDrawableNow)：SDK<33→A1 静态管线、用户关掉「硬件模糊」→静态管线、墨水屏/低内存/强度0→与既有判定一致、非硬件加速 Canvas(软件 layer/截图)→当帧退软件位图(不置持久故障位、下一帧自动恢复)、AGSL 编译或绘制抛异常→置进程级故障位(RowLiquidRuntimeState.shaderFailed)全进程退回静态管线(try/catch 兜住 Throwable、无声降级、日志全进程只打一条、不随行复用重试；该位跨 rebind 与位图重建都不清零、但仅进程内持久(不落任何存储)，用户杀进程重开 App 会重新尝试 AGSL)。两个正交的编译期总闸(不新增用户可见偏好键)：ROW_LIQUID_ENABLED(A2 真折射)与 ROW_PSEUDO_LIQUID_ENABLED(A1 拟液态)默认都 true=API33+ 走 A2、API<33 走 A1；ROW_LIQUID_ENABLED=false=全设备纯 A1(用户做 A2 开/关对比的对照组)；两者都 false=逐像素回到 1.25.9 静态模糊渲染。A1 只在「本行没走成 A2」时才叠加(rowPseudoLiquidEnabled 纯函数判定)，故 API33+ 且 A2 成功的行不会出现「真折射+拟液态」双重叠加。check_settings_mapping.py 依然 PASS，运行期用户兜底开关复用既有 exploreGlassHardwareBlur。本方案路径上无对任何 View 的 beginRecording+View.draw()、无 LiquidGlass/bind 调用，底栏与顶栏既有用法不受影响。单测新增 4 个纯 JVM 文件共 55 例(行高带宽标定×7 密度、位移 1.6 倍钳制、退化输入不为 0/负、uniform 与底栏逐值一致、采样矩阵与既有内联实现逐值一致、绘制期三条件真值表与 1536 种输入全组合性质、拟液态单调性与彩边 ≤1px 与颜色通道不溢出、顶栏采样源祖先拒绝不变量、两个编译期总闸默认 true 与 A1 仅在未走成 A2 时叠加、关 A2 不连带关 A1 的正交性)，既有 ExploreGlassHardwareBlurTest 26 例/LiquidGlassSourceGuardTest 7 例/TopBarGlassSpecTest 4 例零改动零回退，本包 99 例全绿。注：1.25.9 已回退 1.25.8 的行内液态管线(曾导致切换发现页闪退)，本版为重新设计的安全方案而非回滚复原；ll_title 背后没有列表内容、只有主题壁纸层，故行内真折射折射的必然是壁纸，主题壁纸为纯色底时视觉增量≈0(色散与边光也几乎无感)属物理前提，顶栏在覆盖式布局下折射真实滚动内容观感最明显。本环境无法真机/GPU 观感验证，A2 真折射在壁纸底/纯色底的实际观感、顶栏液态在滚动时的录制开销、API<33 拟液态三档差异仍需真机复核

**vH.1.25.9 · 2026/11/07**

- 修复 1.25.8 致命缺陷：发现页书源名行误用底栏同款 StableLiquidGlassView、把采样源绑定到列表 RecyclerView 自身(玻璃视图位于该 RecyclerView 的 item 内)，底层库每帧按采样源整树录制 RenderNode、行内使用让采样源与宿主互相嵌套绘制→RenderNode 重入录制被 hwui 直接 abort、切到发现页即 native 闪退且 Java 侧无崩溃堆栈。回退发现页行液态玻璃管线：ExploreAdapter 不再装配 StableLiquidGlassView、书源名行恢复静态模糊管线 rowBackground 作为唯一背景，item_find_book.xml 改回 LinearLayout(ll_title) 直接铺 bg_find_book_group，ExploreGlassBackdrop 整条液态行管线(supportsExploreLiquidPipeline/ExploreLiquidRowSpec/resolveExploreLiquidRowSpec/liquidRowParams/liquidRowShellDrawable/bindRowGlass/releaseRowGlass/detachRowGlassTracker) 一并删除。新增采样源合法性守卫 LiquidGlassSourceGuard.selfOrAncestorContains(沿 parent 链向上含自身判定采样源是否为宿主自身或祖先、maxDepth=256 防脏链死循环)：StableLiquidGlassView 在 bind/ensureGlass/applyConfig 三条入口统一 rejectIfAncestorSource，采样源为自身或祖先当场解绑移除玻璃层(宁可不显示玻璃也不让进程 abort)，覆盖视图被移到源内部或绕过 bind 守卫的绕路；类注释明确禁止用于 RecyclerView/ListView/ViewPager 的 item 内部。单测：删除 ExploreGlassHardwareBlurTest 中随液态行管线移除的 3 个断言，新增 LiquidGlassSourceGuardTest(7 例：直接/跨层祖先拒绝、自身即采样源拒绝、兄弟与子孙采样源放行、null 与断链终止、环状脏链预算内终止仍命中、256 深度预算余量)。编译无新增告警，全量单测零新增失败用例(基线 48 个失败均为既有 Robolectric/appCtx 环境问题)。注：1.25.8 发现页行向底栏液态玻璃看齐的目标因底层库录制模型与列表项结构天然不兼容而撤销、改由静态模糊管线承载行背景；底栏/顶栏液态玻璃不受影响(采样源为与宿主平级的 contentContainer)

**vH.1.25.8 · 2026/11/07**

- 发现页书源名行接入与底栏同款液态玻璃管线(API 33+，StableLiquidGlassView，参数逐参数对齐底栏 setupLiquidGlassView：blur/refraction/dispersion/tint 进液态着色器、壳层三色+描边进叠在玻璃层之上的壳层渐变)；布局 item_find_book.xml 改 FrameLayout 包液态玻璃层+原 ll_title 线性栏，采样源绑定发现页列表 RecyclerView、随适配器 attach/detach 维护；固态档/API<33/墨水屏/低内存/液态强度0 自动回落静态模糊或无玻璃实底，液态管线强度与底栏同源(GlassMaterialPreset.current 读全局两个液态强度键)、发现页行向底栏看齐。新增全局描边色设置项「描边颜色」(glassStrokeColor，ARGB 十进制字符串、空=不描边、色板取色、可覆盖默认描边、三档材质含无玻璃实底壳层与底栏壳层统一走该来源)；废弃底栏包 borderColor/borderAlpha 字段(Gson 静默忽略、导出不再写)、移除 bottom_bar_border_color/bottom_bar_border_alpha 中英文案。底栏材质档位键 bottomBarEffectMode 收拢为全局单一来源 exploreGlassEffectMode：AppConfig.bottomBarEffectMode 标记 @Deprecated(仅迁移链路可读)、MainLayoutPresetConfig 写全局键、NavigationBarIconConfig 用新增全局读取入口 resolvedExploreGlassMode() 取档位并删包字段 borderColor/borderAlpha 全部读写、新增一次性幂等迁移 migrateLegacyBottomBarEffectModeLocked(旧底栏档位键固化进全局档位、写 exploreGlassModeUnifiedMigrated 标记)、MainActivity 启动早于 UI 调用；强度在 API 33+ 上不再区分日夜间(强度滑杆同写 frostedGlassLevel/liquidGlassLevel、即时驱动底栏与发现页行、日夜间分离仅由静态兜底管线(API<33)使用)、summary 文案同步更新。纯函数化：新增 resolvedExploreGlassMode()/resolveGlassStrokeColor()/supportsExploreLiquidPipeline()/ExploreLiquidRowSpec+resolveExploreLiquidRowSpec()/liquidRowParams()/liquidRowShellDrawable()/bindRowGlass()/releaseRowGlass()/detachRowGlassTracker()/glassStrokeColor() 与液态行装配；FrostedGlassDrawable 与实底壳层新增 strokeColor 入参(全局描边色非空时覆盖默认描边、保留自身 alpha)；ExploreGlassHardwareBlurTest 新增 migrateLegacyBottomBarEffectModeLocked(双固化与幂等)、resolvedExploreGlassMode、resolveGlassStrokeColor、supportsExploreLiquidPipeline、resolveExploreLiquidRowSpec、liquidRowParams 等断言(+159 行)。编译无新增告警，全量单测与 1.25.7 同为基线既有 Robolectric/appCtx 环境问题、本版零新增失败用例。本环境无法真机/GPU 观感验证，发现页行液态玻璃与底栏逐参数对齐后的实际观感、升级用户旧底栏档位固化、全局描边色取色链路仍需真机复核

**vH.1.25.7 · 2026/11/06**

- 毛玻璃收拢为「全局毛玻璃效果」单一来源(顶栏/底栏/发现页三处只读同一份 GlassMaterialPreset，双管线降级矩阵不变)：①顶栏 MainTopBarView 首次真正接入全局预设——原硬编码 blurRadius=18dp/tintAlpha=0.10/dispersion=0.10/refractionHeight=14dp/refractionOffset=26dp 且不跟随任何设置，新增纯函数 topBarGlassSpec(solid 档返回 null 不激活玻璃层、由顶栏实底分支兜底，glass/frosted 档与预设逐值 1:1、dp 乘屏幕密度、tint/dispersion 无量纲直传)；顶栏样式签名纳入档位与日夜间两个全局强度键，全局改档/改强度返回主界面即生效，圆角仍取 TopBarConfig。②废弃「跟随底栏材质」开关(设置页删其 Switch 与跟随态 summary/置灰分支)，resolveExploreGlassMode/readExploreGlassConfig/exploreGlassMaterial/configSignature/底图缓存 key 全部去掉 follow 入参、渲染路径不再有 follow 分支；MainActivity.onActivityCreated 启动即调用一次性幂等迁移 migrateLegacyExploreGlassFollow：旧键 exploreGlassFollowBottomBar=true 的用户把底栏当前档位与强度(frosted→frostedGlassLevel、否则 liquidGlassLevel)双固化到显式 exploreGlassEffectMode + 日夜间 themeExploreGlassBlur/N 两键，再删旧键、写 exploreGlassFollowMigrated 标记，false/缺失则不动任何值，迁移早于任何 UI/渲染读取。③旧包 JSON 字段废弃——ThemeConfig.exploreGlassBlur、NavigationBarIconConfig.effectMode 标记废弃(Gson 静默忽略、导出侧不再写、不写兼容回写代码)，NavigationBarManageActivity/ThemeManageActivity 删除两处手写玻璃配置，毛玻璃完全收拢为全局设置、不再随主题包/底栏包导入导出。④设置页归域：「我的›发现页毛玻璃」→「全局毛玻璃效果」、摘要改为「调整顶栏与发现页毛玻璃的材质预设、微调与渲染方式」，ConfigActivity 从「内容与规则」上提到「阅读与界面」、MyFragment 入口挪到界面域尾部，中英文案成对更新并删跟随底栏相关 4 条字符串。⑤纯函数化：新增 ExploreGlassPrefStore 抽象 + migrateExploreGlassFollowLocked 纯函数(迁移逻辑可注入内存实现单测覆盖)、topBarGlassSpec 纯函数，新增 TopBarGlassSpecTest(4 例)锁住顶栏参数与预设 1:1/solid 返回 null/density 线性换算；ExploreGlassHardwareBlurTest 移除 follow 断言并新增迁移锁口断言(27→多例、逐值比对双固化与幂等)。⑥新增 docs/glass-refactor-class-diagram.mermaid(类图)、glass-refactor-sequence-diagram.mermaid(迁移时序)、system_design.md(全局毛玻璃效果系统设计)。编译无新增告警，全量单测与 1.25.6 同为基线既有 Robolectric/appCtx 环境问题、本版零新增失败用例。本环境无法真机/GPU 观感验证，顶栏接入全局预设后的实际观感(尤其与底栏/发现页逐值 1:1 是否为用户期望的顶栏观感)仍需真机复核

**vH.1.25.6 · 2026/11/06**

- 修复 1.25.5 发现页毛玻璃三条缺陷(三档仍只有 GlassMaterialPreset 一份参数来源，MainActivity 底栏调用点与取值公式逐值未动)：①无玻璃档改为完全不透明纯色块——1.25.5 把图标包 config.opacity(内置 76 / Config 默认 72)原样传给 createSolidShellDrawable 得 0.72~0.76 半透明仍透壁纸，新增 GlassMaterialPreset.solidAlpha/solidColor 与 forceOpaque(默认 false)，仅发现页传 true 把填充色 alpha 钉为 255，底栏两个实底壳层调用点不传、观感不变；实底判定提到墨水屏/低内存降级之前，实底不采样不模糊故这些设备也是纯色块。②透明玻璃与磨砂玻璃肉眼可辨——删系数后两档只剩模糊 11 vs 17.4dp(无壁纸时底图纯色、模糊不可见)、着色 9 vs 20/255、亮边 35 vs 17/255 且壳层描边同值，新增纯函数 resolveExploreGlassRenderParams 仍只读共享预设、按一行文字高统一标定可见度(两档共用增益常量，差异全来自预设自身 blurDp/tintAlpha/dispersion/refractionHeightDp)并由预设 tintAlpha 派生壳层厚度差，磨砂更奶白厚实(着色 61/255、壳层中心约 0.40)、透明玻璃更透且亮边更亮(着色 27/255、亮边 62/255)；硬件 RenderEffect 半径与软件 stackBlur 半径改读同一份 render.blurDp 并纳入底图缓存 key。③主强度与四个倍率滑杆即时生效——绘制层由散落缩放收敛为只读 resolveExploreGlassRenderParams 的产物，四个倍率与强度一次落到最终绘制值；ExploreFragment 用 EXPLORE_GLASS_PREF_KEYS(14 个键)注册偏好监听，滑杆落盘当下合并成一次 notifyDataSetChanged 重绑，onResume 的 configSignature 比较保留兜底，跟随底栏时主强度滑杆仍按设计置灰。降级矩阵不变(仅无玻璃档不再被设备级降级改回透明)，中英文文案成对更新。纯函数单测 12→18 条(实底 alpha=255 且底栏不变、两档可辨差、四滑杆逐项进渲染并限幅、主强度单调、重绑键集合)，18/18 全过；compileAppDebugKotlin 两轮 BUILD SUCCESSFUL(4m52s / 5m20s)，check_settings_mapping.py PASS(17/17 零断链)；testAppDebugUnitTest 改动后 1991 例中 48~51 例失败均为基线既有的 Robolectric/appCtx 未初始化问题(未修改 HEAD 对照为 1985 例中 51 例失败、同样 19 个类)，本次只多 6 条用例且全过、未新增失败用例；收尾加固(QA 独立回归判定 NoOne 后，不改已验证的观感方案与双管线降级矩阵)：①实底不透明决策抽成纯 JVM 纯函数 exploreSolidShellForcesOpaque()/exploreSolidShellColor()，GlassMaterialPreset 新增仅接收已算好填充色的 createSolidShellDrawable 重载作为唯一构造实现、原重载委托于它，底栏 MainActivity 两个实底壳层调用点零改动、逐值不变；②全部偏好键收敛到 ExploreGlassConfigKeys 唯一声明处，readExploreGlassConfig 抽出可注入 ExploreGlassPrefSource 的纯 JVM 重载，设置页恢复默认、即时重绑监听与底栏联动键三处集合全由它派生，新增记录型反向断言单测(实际读键⊆监听集合、日夜两键与 ThemeRuntimeKeys 静态兜底)；③GlassPositionTracker 新增 detach(host)，在 solid/墨水屏低内存/强度0 三个非玻璃分支 return 前显式解绑旧 binding(复用既有 View-detach 路径，不注册新监听、不新增引用、重复调用 no-op)，玻璃档 attach 行为逐值不变；新增 2 条口径单测使该类共 20 条，复验 compileAppDebugKotlin BUILD SUCCESSFUL、过滤单测 20/20 全过、check_settings_mapping.py PASS(17/17 零断链)，全量单测未重跑(QA 已做 base..HEAD 对照、48 个失败为零新增基线问题)；本环境无法真机/GPU 观感验证，运行时效果仍需用户真机复核

- 最终闭合（QA 两轮回归后）：①QA 第 2 轮指出反向断言里 4 组集合代数恒等式（生产集合全由同一份 ExploreGlassConfigKeys 派生，新增键漏登记仍会成立）名实不符，改为只从 PreferKey 常量构造、完全独立于生产声明的手写基准（11 读取/写入键 + 3 底栏联动键 + 14 监听键），把实际读取键、EXPLORE_GLASS_SETTING_KEYS、EXPLORE_GLASS_BOTTOM_BAR_KEYS、EXPLORE_GLASS_PREF_KEYS 逐值与之比较，新增键漏登记即失败，原正向清单也复用同一基准。②实底填充色生产实参锁口：新增 ExploreSolidShellSpec / resolveExploreSolidShellSpec() / withExploreSolidShellSpec() 纯 JVM 出口，solidShellDrawable() 只收集 Android 参数并对规格做字段展开，不再有可漏传的 forceOpaque 布尔实参；新增 1 条单测注入 { it } 拿回同一规格，锁住 6 组图标包 opacity 与底色自带半透明 alpha 时填充色恒 alpha=255、与共享预设 forceOpaque=true 逐位一致，并锁住底栏 false 路径仍为 183/193。③全量单测 48 个基线既有 Robolectric/appCtx 失败属独立测试环境治理，本版只确认零新增，未改测试基建。纯函数单测 12→21 条、21/21 全过；compileAppDebugKotlin 与过滤单测 BUILD SUCCESSFUL in 5m46s、GRADLE_EXIT=0；check_settings_mapping.py PASS、git diff --check 干净；全量单测任务仍 BUILD FAILED（基线既有），但与 QA 独立 worktree 基线报告 283 份 XML 逐份对照 tests 1985→1994(+9)、failures 48→48(0)、errors 0→0、skipped 3→3，失败类集合两边同为 19 个且完全一致、错误分布同为 ActivityThread CNFE 27 / appCtx 11 / 派生 AssertionError 10，无任何 explore/glass 相关类失败。另如实说明：行可见度标定是两档共用的一组增益，发现页最终绘制值不再与底栏逐值相等，但三档取值唯一来源仍是同一份 GlassMaterialPreset，也不是按档位分支的系数表。本环境无法真机/GPU 观感验证，运行时观感仍需真机复核。

**vH.1.25.5 · 2026/11/06**

- 发现页毛玻璃新增与底栏逐值一致的三档材质自动预设：三档不是在发现页既有观感上乘系数，而是新增共享单一来源 GlassMaterialPreset，把 MainActivity.setupLiquidGlass / createLiquidGlassShellDrawable 里分散的公式抽成纯函数，底栏与发现页都从它取值(玻璃档 8+l*10dp / 0.02+l*0.05 着色 / 强色散折射，磨砂档 12+l*18dp / 0.05+l*0.10 着色，壳层三色与描边两档同式，强度映射 level/200 且磨砂读 frostedGlassLevel、玻璃读 liquidGlassLevel)。无玻璃(solid)走底栏同款实底壳层而非透明背景，透明玻璃(glass)取轻模糊/弱着色/由 dispersion 与折射高度派生的边缘高光(行渲染器无折射 shader)，磨砂玻璃(frosted,默认)取强模糊与同款壳层描边；档位值改用 solid/glass/frosted 且旧值 none 归一为 solid，1.25.4 旧总开关关闭仍迁移到无玻璃。进阶区「跟随底栏材质」开启后档位与强度都取底栏当前预设(GlassMaterialPreset.current)，本页档位行与强度滑杆置灰，原档位保留、关闭即恢复；四个倍率滑杆 100=该档预设原值、只在预设值之上线性缩放、切档不清空微调值。发现页删除系数体系，exploreGlassMaterial 产出共享 Params 统一驱动硬件 RenderEffect 半径/软件 stackBlur 半径/tint-shell 三色-stroke，exploreHardwareBlurPx 改为接收预设 blurDp；Params.blurDp、跟随态与底栏两个强度键进底图缓存 key 与 configSignature，底栏改档或改强度返回发现页即重绑；降级矩阵不变。四处映射校验 PASS，参数单测 12 例全过，两轮 BUILD SUCCESSFUL(5m22s / 4m59s)，无新增告警

**vH.1.25.4 · 2026/11/06**

- 「我的 › 内容与规则」新增「发现页毛玻璃」直达入口与独立设置页(9 项，整页进设置搜索、进阶分区默认折叠)：总开关、玻璃强度(与编辑主题页共用日夜间键)、模糊程度/底色遮盖/白色着色/边缘描边四个 0-200 倍率滑杆、硬件真高斯(API31+)、动图壁纸使用纯色底、恢复默认；倍率默认 100 即 1.25.3 观感，经纯函数限幅守住各维度 alpha 上限，模糊倍率同时作用于 RenderEffect 与 stackBlur 并纳入底图缓存 key；configSignature 汇总全部参数，返回发现页自动重绑行背景。四处映射校验 PASS，参数单测 6 例全过，BUILD SUCCESSFUL

**vH.1.25.3 · 2026/11/05**

- 发现页毛玻璃「治本」：API 31+ 改用 RenderEffect 硬件真高斯(独立 RenderNode 只模糊玻璃层，不糊书源名文字/箭头；半径对齐底栏 frosted 12+level*18dp 并限幅 1..80px)，既有 stackBlur 软件管线完整保留为降级基线；新增双份底图缓存 GlassBackdrop(raw/blurred)，硬件失败当帧零等待降级(不闪实底、不透清晰壁纸)，level<=0/墨水屏/低内存/动图壁纸/API 21-30/非硬件 Canvas/RenderEffect 异常逐项兜底；硬件层录制与 Canvas save/restore 改 try/finally 闭合防同帧错位，setColorFilter 补 invalidateSelf；半径换算抽纯函数并补 4 条 JUnit 单测(密度换算/不误乘1.4/限幅/单调性)，修复 DnsBenchmarkLiveTest 既有编译错误恢复单测源码集编译；零新增依赖，API 21-30 行为不变

**vH.1.25.2 · 2026/11/05**

- 发现页毛玻璃降采样提精度(6→3)减摩尔纹/色块(观感强度不变，耗时略升但仅首次构建)；动图(gif/webp)壁纸玻璃脱节降级(取样首帧改走纯shell实底，与背景层动画脱钩)

**vH.1.25.1 · 2026/11/05**

- 体验优化 P0/P1/P2 落地：全应用异常去技术化(UiErrorMapper 非技术文案+四态降级:无书源/全失效/网络/超时)、相对时间本地化(14中英模板/英文复数)、发现页经典主线程减负(重活在IO/在途去重/毛玻璃位置缓存/低内存降级)、现代套件超时兜底(withTimeoutOrNull包withPermit不饿死并发)、三形态交叉淡入(260ms)+进程内滚动快照恢复、设置搜索别名(searchKeys)互链、玻璃/背景衬底统一(imageBgAdaptiveScrim)、书架项复用统一衬底；修复错误分类顺序(FileNotFoundException先于IOException/确定性失败不重试)、经典发现空态语义(无匹配不再误报暂无书源)、滚动恢复加固(首帧(0,0)不覆盖快照)、玻璃监听防泄漏(GlassPositionTracker uninstall旧目标/仅清自带监听)、evalUiJs去重键含infoMap、设置搜索CI门禁(verify.yml)

**vH.1.24.1 · 2026/11/05**

- 设置搜索索引改为由 Compose 设置 spec 直接生成(不再解析遗留 pref_*.xml；新增项自动可搜、别名进搜索，并补齐朗读弹窗30+项/菜单编辑/高亮/段落/书架/评论/发现订阅/页面布局等此前搜不到的项)；新增独立设置页(书架设置合并显示13项+启动5项、音频、评论、漫画视频、页面布局)；删除15个遗留 XML 偏好文件；A 层死代码清理(删死键 cacheManage/updateSourceStrategy、5 个死分类字符串、editTemeAuto→editThemeAuto、封面硬编码 key→PreferKey 常量)；发现/订阅页模式上提到内容与规则；i18n 模块化拆分(40+ strings_* 文件 + 批处理工具)；一级行 RowSpec 收敛

**vH.1.23.2 · 2026/11/01**

- 修复重建/切主题时偶崩：离屏书架 Fragment 的 View 已被 ViewPager2 销毁却仍被 MainActivity 反向调用 upSort() 抛 IllegalStateException；新增 BaseBookshelfFragment.isViewReady()(isAdded&&view!=null) 守卫、recreate() 仅 View 就绪才排序、BookshelfFragment1/2.upSort() 同步加守卫；MainActivity 新增 recreateRequested 防同实例重复重建(漏掉由1.5s安全网补发)

**vH.1.23.1 · 2026/11/01**

- 重做「我的」设置页交互与分区：主题模式改为行内分段控件(当前项高亮、一次点击直达，替代原弹窗二次选择)；Web 服务行交互契约可预测化(整行点击=切换开关恒定不变，运行中的"复制地址/浏览器打开"收进Switch左侧"⋯"入口)；设置分区按用户任务域重组(阅读+外观→阅读与界面；书签/阅读记录归入数据与工具)；设置内搜索命中片段染强调色高亮(含 Unicode 小写变长降级防崩)；debug 包进页面校验搜索深链断链当场拦下；搜索过滤 remember 化不再每次重组重跑全量；补无障碍语义与分区文案

**vH.1.22.1 · 2026/11/01**

- 评论打开方式扩展为四模式(新增"纯联网(不用快照)"；网络优先支持保鲜期内快照秒开、后台刷在线页覆盖)；新增快照保鲜期(过期标注"已过期"并退出秒开通道)；新增离线评论模式(三点菜单记录/统一发送/导出/清空)；段评预热失败退避表落盘持久化(跨启动生效，压住无效抓取)；WebView评论页加载看门狗(12s卡住触发失败页：重试/关闭/复制详情)与在线覆盖前恢复阅读位置防弹回顶部；快照徽标"快照·N前/已过期"；段评跨段多选；配套单测

**vH.1.21.1 · 2026/10/29**

- 新增评论快照手动清空+占用统计(缓存管理→评论快照状态：已缓存X章·占用Y+清空入口，配套ReviewSnapshotStore.clearAll/totalBytes)；段评显示快照时浮出"快照·非实时"徽标(在线覆盖/失败页收起)；修复日/夜切换后页面停留旧主题(ThemeConfig三步容错不阻断事件、MainActivity recreate改post防合并丢弃+1.5s安全网补发、ExploreFragment订阅主题变化补刷书源框)；清空快照后ResourceStore先判blob存在再读索引防崩

**vH.1.20.1 · 2026/10/28**

- 新增凭据静态加密存储(SecurePrefs: AndroidKeyStore+AES-GCM，加密 WebDav密码/S3密钥/AI Key/Web口令，兼容明文降级、换设备恢复返回null按未设置)；Web服务无口令仅绑回环(防局域网无鉴权增删书源)，WebServiceGuard fail-closed；崩溃UX(后台线程不再二次崩+精简提示"崩溃日志已记录")；书源评分删除前缀关系误删修复；弹幕图文线程治理(共享IO+缓存+去重)；WebService加Volatile

**vH.1.19.2 · 2026/10/28**

- 修复漫画进度监听按身份移除(不再误删其它VH/重试的监听致进度条停死)；评论快照章数计数并发锁+失效防虚高；内存防无界(CacheManager淘汰清deadlines/解析规则缓存上限16/视频链接缓存过期清理/规则导入中转缓存30分TTL)；CacheBook用户停止真正上抛取消(不误当下载失败)；全库搜索被新搜索取代取消上抛；插图编辑读图移IO+代际号防过期结果；AI朗读selectedIds主线程写+Debug加Volatile

**vH.1.19.1 · 2026/10/28**

- 新增「评论缓存静默通知」开关(默认开，进度/完成/失败不进通知栏)；评论缓存从前台服务(ReviewCacheService)改为进程内抓取(ReviewCaptureHost)，默认不再常驻通知栏、进程回收后落盘重派不丢；一批易崩逻辑抽纯函数策略+单测(Sqlite IN 分片/CacheExpiry 内存TTL/CoverThumbnail 回收/重试上限/段评退避换源误伤/分页死循环上限/图标降采样/章节号夹取)；ReadBook.preDownloadTask 加 Volatile

**vH.1.18.3 · 2026/10/28**

- 防御性加固：偏好坏值全面兜底(threadCount 1-999/download间隔非负/漫画自动翻页≥1/EInk阈值0-255/段评模式白名单回退)；数据修复新增书架排序/布局/繁简/系统字体坏值夹取；目录变短章节号越界全链路夹取(阅读/漫画/听书/缓存管理)；段评/WebView/AI 内层超时走快照兜底仅真正取消上抛；导出收集够即停+subList端点夹紧；修缓存文件名正则双反斜杠bug

**vH.1.18.2 · 2026/10/27**

- 修复离线缓存起点错判（跳章后落库进度未同步、仍从第 1 章重抓，评论增量缓存跟着错）；起点/末章按目录长度 clamp，目录变短后不再出现反向区间报错

**vH.1.18.1 · 2026/10/27**

- 阅读设置新增「预取下一章」（后台抓下一章落盘，翻页免等网络）与「仅 WiFi 预下载」开关；正文加载骨架屏（消除整页闪烁）；目录分页失败保留旧完整目录+单页重试；正文内存 LRU 缓存；目录加载进度/无网络文案

**vH.1.17.1 · 2026/10/27**

- 新增发现页首屏快照缓存（秒开，30 天 TTL 最多 120 条，进页先展示上次内容后台续拉）；章节加载卡死自愈（超阈值强制丢弃登记并重试）；修复发现页跳页刷新圈卡死；RSS 清缓存加确认；发现页未解析到分类空态

**vH.1.16.1 · 2026/10/26**

- 新增订阅源批量校验（多选后校验，逐源成功/失败+进度）；订阅源批量操作加数量 toast、筛选当前项标记；RSS 收藏/订阅源/文章空态文案与删除撤销；保存/排版切换提示补全

**vH.1.15.1 · 2026/10/26**

- 书源管理页记住上次排序/分组方式（LocalConfig 持久化，进页面恢复，存 name 防错位+坏值回退手动排序）；空态提示更清晰（无书源/搜索无结果分别给指引）；修复冷启动空态闪烁

**vH.1.14.6 · 2026/10/25**

- 完善段评失败处理：新增加载失败页（六类原因+重试仅在有意义时出现，替代原异常堆栈）；评论引擎未知协议/数据接口不支持时回退网页而非崩溃；快照按保鲜期+容量自动清理；抓取结果 15s 复用窗口；高级设置补齐评论图片压缩开关与压缩上限

**vH.1.14.5 · 2026/10/25**

- 修复「我的」页 RSS 订阅管理/阅读记录/AI 设置图标崩溃：原指向 `<selector>` 双态 drawable 被 Compose painterResource 加载会抛 IllegalArgumentException 崩掉整个 Tab，改单态矢量并补注释

**vH.1.14.4 · 2026/10/25**

- 重构设置页：原「其它设置」30+ 项平铺拆为阅读/网络/存储/高级四分类页 + 面包屑导航，抽出共用声明式 helper；修复评论压缩阈值下限钳制、坏配置降级而非崩溃、未知退避方式不再 error、折叠分区静默失效

**vH.1.14.3 · 2026/10/24**

- 优化段评弹窗打开体验：新增加载骨架屏（不再空壳无反馈）、快照 HTML 内存直传不写临时文件、首屏图片让位使文字先出、WebView 按内容指纹复用并预热

**vH.1.14.2 · 2026/10/24**

- 修复段评/评论设置在阅读页不可达：原 book_read.xml 的 optionsMenu 在阅读页无 UI 入口，现统一迁入阅读页三点菜单（缓存评论/打开方式/保鲜期/仅 WiFi 预热/离线模式）；离线评论模式切换逻辑合并去重，新增缓存评论开/关提示

**vH.1.14.1 · 2026/10/24**

- 新增设置页「评论缓存」分区（缓存评论总闸 + 自动下载评论/缓存楼中楼回复/缓存头像/缓存图片/压缩头像）与阅读菜单「评论打开方式」「段评快照保鲜期」对话框
- 修复段评点击快照损坏/解析失败时卡死与空转超时；预热超时不吞协程取消、单按钮超时按失败退避；统一三模式（网络/快照优先/仅快照）语义

**vH.1.13.1 · 2026/10/24**

- 新增段评预热：阅读页排版后后台抓前后章评论快照，点段评图标在快照优先/仅快照模式 0 秒可见；新增「仅 WiFi 预热段评」开关与「快照保鲜期（默认 3 天）」设置，阅读菜单可切
- 修复段评图片点击快照/网络打开源键不一致（paragraph_rule_<id> 规则宿主登录态一致）；段评按钮支持段落规则 pclick，与用户点击同一执行环境（翻章取消/超时可穿透）

**vH.1.12.9 · 2026/10/24**

- 优化段评点击性能：固定文本（兼容层+jsLib+点击脚本）按内容哈希缓存编译结果，重复点击不再重编译（Rhino 解释模式开销），新增单测锁行为
- 修复正文缓存失效与真 LRU、缓冲边界判断、分章与读正文共锁、书架「已更新」角标漏赋值与查询缓存、全库搜索懒索引存在性改内存键集合、无规则分章进度、进度节流、编码切换单例
- 修复点击脚本取章节改用 currentChapterForClick（避免索引过期定位错章）；目录每章显示缓存状态图标（已缓存打勾/未缓存云朵）

**vH.1.12.8 · 2026/10/23**

- 修复阅读本地 txt 时跨界章节内容可能被静默截断的问题（InputStream 的 skip/read 允许部分读入，原来只读一次且信任 available()），已改为循环读满/跳满
- 修复切换编码后仍按旧编码解码的问题（TextFile 单例 charset 字段不刷新，原来要杀进程重进才生效）
- 大 txt 首次打开时分章显示进度（「正在解析目录 45%」），换编码/换目录规则重分割同样有反馈
- 编码自动检测误判时主动提示（解码样本替换符比例过高即 toast 提醒，可在阅读菜单切换编码）
- 书架新增「已更新」角标：本地 txt 文件在磁盘上被改动过时，网格封面显示「已更新」、列表项显示「本地文件已更新」
- 书籍详情页「更多」菜单新增「切换编码」入口（本地 txt），切换后正在阅读会立即重载
- 本地 txt 阅读时懒加载建全库搜索索引，全库搜索可搜到已读章节（有存在性守卫，不重复建）
- 已读章节增加内存 LRU 缓存（最近 12 章），翻回旧章节不再重复读文件+解码
- 去掉分章结束时的强制 System.gc()；全量单测 1814 用例 0 失败

**vH.1.12.7 · 2026/10/23**

- 朗读（Read Aloud）子系统继续补全纯逻辑回归网：音效预筛黑盒（空输入/cue 模式 trim+去重/单命中字段/同 cue 重复/段落偏移/exclude 上下文过滤/上下文字符数边界/排序）、BGM 播放器纯函数抽取（buildCueKey 构造、computeVolume 音量计算，bgm 与 sfx 共用）
- 全部为内部重构（仅抽取文件级 internal 纯函数，行为零变化），无用户可见功能变化；全量单测 1814 用例 0 失败

**vH.1.12.6 · 2026/10/23**

- 朗读（Read Aloud）子系统补全纯逻辑回归网：响度/压限算法（dB 换算、说话人键、JSON 解析与旧格式兼容）、语音规划（角色名归一化、段补全、相邻合并、对话分侧）、角色预处理黑盒、语音引擎配置 JSON 往返——抽为可单测纯函数并锁定行为
- 全部为内部重构（仅放宽私有函数可见性为 internal，行为零变化），无用户可见功能变化；全量单测 1792 用例 0 失败

**vH.1.12.5 · 2026/10/23**

- 修复 Epub 的 rem 间距失效：解析时 em 判定先于 rem，"2rem" 会被误当作 em 解析失败，导致用 rem 写的 margin/padding 实际被忽略；已调整判定顺序并用测试锁定
- Epub CSS 值解析抽为可单测的纯对象 EpubCssValues（颜色/长度/间距/盒简写），并消除 Epub 子系统里 4 处重复副本（-200 行），顺带修正 model 层不应依赖 ui 层的层级倒挂
- 书籍显示样式决策抽为纯策略 BookDisplayStylePolicy；ReadBook 拆分后的锁竞态窗口补并发测试实证关闭
- 对 1.12.4 之后改动做交叉审查（零隐藏 bug）；Epub CSS 解析基础新增 24 个单测
- 全量单测 1748 用例 0 失败

**vH.1.12.4 · 2026/10/22**

- 修复预下载章节索引越界：前向区间会把不存在的"第总章数章"加进下载计划、后向会加入负索引，下游会为不存在的章节建缓存任务，已夹到合法范围
- ReadBook 拆分（行为保持）：章节内容管线（取正文→下载→装槽位，含竞态守卫）独立为 ReadBookContentLoader，ReadBook 2080→1362 行；排版键、进度同步决策、预下载选章等抽为可单测的纯函数；对外调用面零改动

**vH.1.12.3 · 2026/10/22**

- 阅读页纯内部重构（无功能变化，F/G 区拆分收尾）：F 区章节标题装载抽为 AdvancedTitleLottieController，PageView 2074→1200 行，全量 1637 单测 0 失败

**vH.1.12.2 · 2026/10/21**

- 阅读页纯内部重构（无功能变化）：PageView 拆分为标题/动效纯逻辑模块，章节加载竞态守卫与阅读进度百分比计算抽为独立纯规则，新增大量单测锁行为、补真机验收清单

**vH.1.12.1 · 2026/10/19**

- 新增 Web 服务可选访问口令（堵住同局域网任意人可增删书源、读取登录态的缺口）：设置页可设口令，支持 Authorization/Cookie/?token= 三种来源，未授权连页面都打不开，复制地址自动带 ?token=
- 修复 Web 口令 review 缺口：WebSocket 握手裸奔(远程代码执行面暴露)、fail-open 放行、特殊字符锁死 401、token 明文落盘、跨域预检被卡、改口令后地址不刷新，并改常量时间比较
- 修复口令启用后浏览器打开只返回 unauthorized、被前端误判「后端连接失败」：改按 Accept 协商返回 HTML 说明页（API 仍返回 JSON）
- 重构 PageView 第一轮（Lottie 标题/图片逻辑抽离，PageView 2821→2465 行）+ 抽取朗读/AI 悬浮窗等硬编码文案

**vH.1.11.2 · 2026/10/18**

- 优化书架封面冷启动预热（首屏先预热已落盘缩略图，避免默认封面闪烁）+ 新增 baseline profile 基线模块缩短冷启动
- 修复书源回收站撤销数据回归（1.9.1 引入，撤销后登录态/JS 变量/评分不再归零）、编辑器保存误清数据、回收站关闭残留、恢复与过期清理竞态
- 修复基线采集包名错配、崩溃摘要异步落盘丢失、书架预热协程 requireContext 崩溃等 review 抓出的多处问题

**vH.1.11.1 · 2026/10/18**

- 新增外观套件删除：导入的主题卡片可一键删除（此前只能编辑/长按）
- 新增分组封面清除：分组编辑弹窗封面旁「清除」按钮可清空已设封面
- 修复书籍信息组件拖拽排序错乱（拖动期间用过期的列表快照导致跳位）

**vH.1.10.2 · 2026/10/18**

- 修复目录章节整行点击失效（只在文字区域可点），整行任意位置点击均可跳转章节

**vH.1.10.1 · 2026/10/18**

- 新增字体「导入字体文件」入口：多选 ttf/otf 直接复制进应用字体目录，绕开部分 ROM 文件夹选择器读不出内容的问题
- 修复字体路径为 file:// 形式时静默回落默认字体（选中字体后正文没变化）
- 修复配置了字体文件夹却读不出来时只给空列表、没有任何提示
- 适配 Android 17 本地网络保护：Web 服务开启前申请本地网络权限，局域网请求被拦截时提示补授权

- 新增书架「显示阅读进度」开关，书籍行可显示已读百分比
- 新增视频播放「跳过片头片尾」：片头秒数、片尾秒数分别可调，片尾结束自动进入下一集
- 修复目录加载失败或书源缺失时无法继续阅读的问题：自动回退到本地缓存目录（可离线读已缓存正文）

**vH.1.9.4 · 2026/10/17**

- 修复阅读页与视频播放页跟随系统切换日/夜间模式时标题栏、控件与弹窗停留在旧配色不刷新的问题

**vH.1.9.3 · 2026/10/17**

- 修复 RecyclerView 尾视图「ViewHolder 必须非 attached」崩溃、订阅规则重复与同毫秒互相覆盖
- 修复 RSS `<js>` 缺尾标签崩溃/分类丢失、订阅源导入重复与单条失败整体丢失、阅读页 IO 线程弹窗崩溃与自签证书打不开
- 修复 WebView 池误拆使用实例导致白屏、订阅规则拉取失败不重试
- 优化书架封面闪烁（进程级封面缓存）、RSS 文章批量查库与流收集生命周期门控

**vH.1.9.2 · 2026/10/17**

- 修复跟随系统切换日/夜间模式时六个 Tab 主题切换延迟、部分 Tab 不一致的问题
- 外观套件投影仅在真的改变本模式主题时才补发刷新，避免无谓的界面重建

**vH.1.9.1 · 2026/10/16**

- 新增书源删除撤销：删除后可点「撤销」恢复被删书源
- 新增书架空态引导（导入书源 / 添加本地书籍）与搜索、RSS 列表空态/加载占位
- 新增统一触觉反馈，长按等操作带震动反馈
- 修复目录替换可能留下半写状态、弹幕解析单条异常导致整体中断等问题

**vH.1.8.3 · 2026/10/16**

- 全面优化启动与滚动流畅度：数据库预热移至 IO 线程、仅保留相邻 Tab 常驻、列表 DiffUtil/payload 增量刷新与绘制测量缓存
- 默认开启渲染优化；封面恢复内存缓存、RSS 图补充磁盘缓存；主题色板增加进程级缓存
- 修复自定义背景下对话框文字可能深底深字/浅底白字的问题

**vH.1.8.2 · 2026/10/16**

- 修复阅读页打开书籍时因字体缓存字段初始化顺序导致的崩溃（NPE）

**vH.1.8.1 · 2026/10/16**

- 修复多线程下载章节时并发修改导致的异常与数据损坏
- 修复导入单条替换规则（非数组）失败、权限/导出缺少参数时空指针崩溃
- 修复审阅快照资源流未关闭的泄漏，及分组管理对话框重组时重复订阅
- 持续优化 Compose 状态收集迁移到 collectAsStateWithLifecycle

**vH.1.8.0 · 2026/10/16**

- 新增通用背景可读性组件，自定义背景图模式下书架/发现/目录/阅读记录/RSS 文章/搜索/首页等页面文字自动加投影与衬底，普通主题观感不变

**vH.1.7.7 · 2026/10/16**

- 书架自定义背景图模式下书籍名标签加自适应衬底条，普通主题观感不变；封面下书籍名加轻投影更清晰
- 修复复制超大文本（如巨型崩溃栈）可能触发 TransactionTooLargeException 崩溃

**vH.1.7.6 · 2026/10/16**

- 修复 JS 聚合源解析崩溃（光遇聚合.json 等大量源「详情页出错」的根因）
- RSS 纯文章源强制套主题纯色底，日夜主题下正文对比度更佳

**vH.1.7.3 · 2026/10/08**

- 新增无图正文回退原网页：图片样式订阅源提取不到图片时加载原网页由站点 JS 渲染（阅读菜单可切换，默认开启）
- 修复图片加载：缺失请求头时补默认 Accept/User-Agent，修复部分 CDN/WAF 图床不返回图片
- 修复封面提取：列表规则命中多图时封面只取首个有效 url

**vH.1.6.2 · 2026/10/08**

- 新增气泡 SVG 导入净化（去除 xml 声明/DOCTYPE 并映射占位符，提升 AndroidSVG 渲染兼容性）
- 新增 RSS 源收藏与分享菜单
- 旧版数据导入支持备份压缩包(zip)与单个 json 文件，导入加等待框与后台协程
- 气泡管理/编辑/快捷切换对话框与阅读页补充颜色选取等交互
- RSS 阅读页网页态按当前地址回查收藏状态，星标显示与收藏库一致
- 修复网页态星标状态陈旧、收藏源只增不减
- 收紧气泡 SVG 事件处理器校验，降低注入风险

**vH.1.5.1 · 2026/10/08**

- 新增 AI 正文外发授权闸门，发送章节正文前弹窗授权（每次询问/始终允许/始终禁止）
- 新增 AI 敏感字段本地加密（AndroidKeyStore AES-256-GCM），密钥不随备份导出
- 新增 AI 全局请求限流与指数退避，避免并发打满上游触发 429
- 新增 AI 用量追踪，按日统计输入/输出 token 与请求数并在 AI 设置展示
- 增强 AI 书架工具能力
- 修复正文授权「仅本次允许」误放行与状态不一致
- 修复限流器 permits 超容量时无限自旋死循环
- 修复 RSS 列表 2↔3 列切换时文字大小不刷新

**vH.1.4 · 2026/10/07**

- 修复备份/恢复数据丢失隐患，新增偏好文件备份与解密兜底
- 修复我的页偏好读取与主题切换崩溃
- 修复订阅与发现页多处隐藏 bug，重构协程默认作用域
- 修复对话框显示回归

**vH.1.3 · 2026/10/07**

- 修复更新检测 ABI 匹配与内容类型门禁，避免有更新却提示已是最新
- 解析引擎对非法 JsonPath/XPath/正则/空响应体降级，修复多处崩溃
- 封面加载失败集合改用线程安全结构，WebDav 主线程初始化异步化
- ContentObserver/ViewTreeObserver 监听正确反注册，修复资源泄漏
- 多处空安全断言改为安全调用与兜底，清理死代码与乱码串

**vH.1.2 · 2026/10/07**

- 发布流程回归本机构建双包：正式版（arm64，LegadoH 签名）+ 调试版（全 ABI）随 Release 一同发布，构建与发布脚本参数化，修正包支持直接重传
- 加速管理移除「更新通道」选项，更新固定走 GitHub Releases，界面仅保留 GitHub 加速代理
- 移除 Gitee 渠道全部相关代码（同步脚本、CI 同步、更新策略常量），检查更新为 GitHub 单通道
- 本地构建兜底 versionCode 与正式发布统一为基线偏移方案

**vH.1.1 · 2026/10/07**

- 发布提速：正式包与调试包改为并行异步构建，调试包与正式包同版本号随 Release 一同发布
- 清理上游品牌与链接残留（含多语言文案），关于与分享信息统一指向 legado-H 仓库
- 移除指向第三方仓库的 Gitee 更新通道，检查更新收敛为 GitHub Releases 单通道
- 修复 Web 界面构建产物不自动提交的问题
- 调试发布工作流不再覆盖正式 Release 的 APK 与更新说明
- 版本号方案统一为基线偏移，避免时间戳数值未来越界干扰更新判断

**vH.1.0 · 2026/10/07**

- 新增「自动生成封面」：无真实封面地址的书籍可用 HTML 模板生成封面，支持 {{bookName}}/{{author}} 变量与多模板管理（我的-界面设置-封面）
- 现代发现页顶栏新增三点菜单，提供「编辑书源」「搜索书籍」动作
- 封面加载失败或挂起时自动重试（单次 12 秒超时、最多 2 次、间隔 1.5 秒），不再永久停留占位图
- 书籍详情页目录加载失败时回退展示本地缓存目录并提示
- 发布规则切换为 H.x.y 版本号，更新通道与检查更新同步适配

**v3.2610071125 · 2026/10/07**

- 修复 Compose retained store 跨 Activity 复用竞态：WaitDialog、NumberPickerDialog 等 ComposeView 设置唯一 id，避免无 id 时跨窗口共享
- 恢复完成后由 RECREATE 改为整应用重启，规避多 Activity 同时重建击穿 Compose「tried to enter composition twice」断言（vivo / Android 16 实测）
- ReadAloudSystemFloatingWindow、ShareNotePreviewOverlay、TextActionMenu 等同步调整

**v3.2610070743 · 2026/10/07**

- 重写恢复流程：恢复过程异常时自动回滚到恢复前状态，不再出现恢复失败中断报错
- 云端恢复支持资源包：检测到字体/背景图等资源包时询问是否一并恢复，资源文件不再缺失
- 本地恢复同样支持资源包：从备份路径选择主备份包时自动发现资源包并询问
- 恢复列表不再显示资源包选项（由询问弹窗统一处理）
- 新增书架分组封面备份与恢复：换设备后分组封面不再空白
- 修复恢复后书籍封面空白：封面文件下载后自动修正失效的封面路径
- 修复字体库目录中的字体未纳入备份的问题；修复资源包重复条目导致备份失败
- 修复执行请求头规则时把任务取消误报为错误

**v3.2610062211 · 2026/10/06**

- 「字体」选择列表的整个字体库纳入资源包备份，换设备恢复后字体列表完整

**v3.2610062119 · 2026/10/06**

- 资源包备份改源级指纹判定：备份内容不变时完全跳过打包与上传（不生成 zip、不写盘、不传输）
- 修复资源包本地同步误复制主备份包、换备份目录后本地资源包缺失不补齐的问题

**v3.2610061042 · 2026/10/06**

- 修复资源包跳传失效与被旧备份清理误删：备份内容不变时不再重复上传资源包

**v3.2610061001 · 2026/10/06**

- 新增「资源文件单独备份」：字体、背景图、角色头像拆分为独立资源包，主备份包保持轻量；资源内容未变化时自动跳过云端上传

**v3.2610060113 · 2026/10/06**

- 新增每书独立阅读预设：阅读样式面板开启「仅本书预设」后，样式调整只对当前书籍生效，不影响全局预设
- 新增书架变动自动备份：书架加入或移除在线书籍后自动备份一次（默认关闭）；恢复备份时支持「按备份覆盖书架」（默认关闭）
- 新增调试悬浮球：关于页开启后显示可拖拽悬浮球，随时一键打开调试日志
- 书籍简介页 WebView 改用即用即毁池，与全局池隔离不再复用
- 修复换源列表点击当前书源行静默无反应
- 修复恢复备份期间自动备份可能删掉正在解压目录的竞态

**v3.2610051954 · 2026/10/05**

- 加速管理隐藏 Gitee 更新通道，策略归一为 GitHub 独享（历史 Gitee 偏好自动迁移）
- 书架空白兜底加固：兜底渲染前校验分组未切换，避免短暂错误渲染

**v3.2610051414 · 2026/10/05**

- 修复更新安装后书架偶发整页空白（分组与书籍不显示）的问题：快照恢复失败时自动兜底渲染分组，回到书架页时书架为空则自动重启数据加载

**v3.2610051308 · 2026/10/05**

- 备份包体积优化：书籍源、目录、正文缓存等文本内容改用更高压缩级别，备份包更小、上传云端更快
- 图片/epub/音视频等已压缩资源跳过无效压缩直存，压缩阶段耗时基本不变

**v3.2610050959 · 2026/10/05**

- 修复年度报告页崩溃（Activity 未注册到 Manifest）
- 修复检查更新始终下载 debug 包的问题：点击下载时若同时存在正式包与 Debug 包会弹出选择界面，仅有正式包时自动下载正式包

**v3.2610050846 · 2026/10/05**

- 默认主页支持选择「首页」（我的-其他设置-默认主页）
- 「我的-界面设置」新增底栏「统计」页显示开关
- 订阅页（经典模式）右上角新增布局切换图标，支持 1/2/3 列显示订阅源，切换后自动记忆

**v3.2610042230 · 2026/10/04**

- 备份大幅提速：书籍缓存、阅读字体、主题背景图、角色头像等大体积资源改为直接从源目录打包，跳过「先复制到备份目录再压缩」的中间环节；压缩流启用 64KB 缓冲与快速压缩级别，备份耗时大幅缩短
- 新增备份进度界面：实时显示当前阶段（整理数据/压缩文件/保存/上传云端）与压缩百分比进度条
- 进度界面右下角支持「后台继续」：关闭界面后备份照常进行，完成后弹出提示；备份进行中重进设置页可重新查看进度

**v3.2610042038 · 2026/10/04**

- 启用 R8 代码混淆与资源裁剪，安装包大幅瘦身：arm64 正式版安装包由 42.2MiB 降至 25.0MiB（约缩减 41%）
- 完整保留书源 JS、Gson 数据持久化、WebView 桥接等兼容规则，功能不受影响

**v3.2610041837 · 2026/10/04**

- 修复中文设备下首页模块管理、合集等界面显示英文的问题（补齐简体与繁体中文共 78 条翻译）
- 首页入口固定显示在底部导航栏最左侧第一位（存量用户自动迁移）
- 「我的-界面设置」新增「首页」开关，可隐藏底部导航栏的首页入口

**v3.26.10041758 · 2026/10/04**

- 整体移植 legadoC（阅读Color）四大体系：
- 段评快照评论体系：阅读界面可查看段落评论并缓存章节评论快照供离线阅读；新增离线评论模式，无网络时评论自动入队，联网后一键批量发送
- 缓存下载协调器：正文、媒体与评论快照下载统一排队调度与重试；缓存管理页支持评论快照状态查看与单章重试补缓存
- 书架合集与首页自定义模块：书架支持合集（宫格/列表/封面组合）与分组选择；首页新增自定义模块与合集入口
- 正文插图与音频块播放：网络书源可在正文插入图片与音频，阅读页支持音频块播放/暂停/进度拖动、多图滑动查看与插图编辑，目录页新增插图 tab
- 修复首次进入书籍详情页点击「查看目录」无法加载：目录仍在后台加载时会等待完成后自动打开，不再误报「目录列表为空」
- 修复评论快照重试崩溃：重试改走统一调度，并对评论不完整的章节降级补缓存
- 修复退出阅读界面后音频块仍在播放：退出时停止播放并释放播放器
- 修复下载通知进度错位、首页加载被取消后残留陈旧错误提示

**v3.26.10032120 · 2026/10/03**

- 移植 Legado_Max 五项功能（正则测试、崩溃日志复制、调试日志体系、规则回收站、缓存备份导出）：
- 替换规则编辑页新增「正则测试」，支持正则试运行、匹配高亮、实时替换预览与忽略大小写/多行/点号匹配换行开关
- 崩溃日志与文本弹窗新增一键复制全文按钮
- 新增调试日志体系：调试日志中心汇集应用日志、Toast 与崩溃记录，「我的 → 关于 → 调试日志」可查看与导出，便于排查书源问题
- 新增规则回收站：书源、订阅源、替换规则、TXT 目录规则、网络 TTS、字典规则、高亮规则共 7 类规则删除前自动入站，默认保留 7 天可随时恢复；支持分类筛选、搜索、勾选批量恢复/彻底删除，入口位于「我的 → 同步与服务 → 规则回收站」
- 新增书籍缓存单独导出：勾选书籍打包为含索引的 ZIP，可跨设备恢复书架、章节目录与正文缓存；与常规备份恢复互通，「缓存管理」页新增入口
- 移植 Max 自绘选区放大镜：长按选择文本时显示放大镜，跨页选择更精准，替换系统 Magnifier
- 快速滚动条重写为 Max 浮动拖柄实现并移除第三方依赖
- 导出/导入全流程切换 IO 线程执行并补充失败提示；章节目录恢复改为事务写入；同名不同作者书籍不再误匹配，避免正文串书

**v3.26.10031619 · 2026/10/03**

- 中文连续字重：系统字体按中文回退阶梯估算实际渲染字重，差额以描边加粗/背景擦除补偿；可变字体直接走 wght 轴，支持任意中间字重连续渲染
- 音视频地址刷新后找回缓存：播放地址失效时按「章节记录地址 → 清单记录地址 → 缓存正文地址」三级探测找回已缓存媒体，命中后自动回写章节记录
- 视频边播放边缓存：视频播放即写入书级缓存（默认关闭，视频设置中可开启）；缓存管理页可探测音视频缓存状态
- 缓存管理页全量 Compose 化：三分类 Tab、摘要、书籍卡片与批量操作全部迁移 Compose 渲染
- 修复全局缓存目录 SimpleCache 实例复用、file:// 本地 mpd 播放回归、可变字体与描边双重补偿、缓存清理前释放媒体缓存实例等问题

**v3.26.10030808 · 2026/10/03**

- 修复「检查更新」在已是最新版本时仍提示可更新：Release 资产文件名带 _LegadoH/ABI 尾段时版本号解析失败，现兼容两种命名
- 重写 APK 下载：改用应用内网络栈，支持断点续传、失败自动重试、真实下载进度与明确错误提示

**v3.26.10030000 · 2026/10/03**

- 修复「备份书籍文件」开关在备份设置页不显示的问题

**v3.26.10022331 · 2026/10/02**

- 备份增强：阅读字体、界面字体（日夜间）纳入备份并自动修正恢复路径
- 修复主题背景图（主界面/详情页/面板）此前从未真正导出的半成品闭环
- 新增「备份书籍文件」开关：已下载书籍本体与正文缓存纳入备份，换设备免重下

**v3.26.10022231 · 2026/10/02**

- 书籍详情页新增「查看目录」按钮：底部操作行改为删除书籍/查看目录/阅读三等分布局

**v3.26.10022213 · 2026/10/02**

- 发现页毛玻璃滑杆直接对应遮盖度：100% 接近完全实底，低档仅轻磨砂，保留垂直渐变与描边

**v3.26.10022033 · 2026/10/02**

- 消除毛玻璃行背景横向条纹：改用纯软件模糊并加大模糊量抹平高频纹理，保留大块明暗结构

**v3.26.10022014 · 2026/10/02**

- 修复毛玻璃模糊在新内核机型上因原生库不适配 16KB 内存页而静默失效：加入纯软件 StackBlur 兜底，所有模糊在所有机型上真正生效

**v3.26.10021909 · 2026/10/02**

- 修复毛玻璃行背景退化成纯色色块、亮部拉成白色横带的问题
- 主题编辑中的「发现页毛玻璃效果」滑杆确定后返回发现页立即生效

**v3.26.10021838 · 2026/10/02**

- 修复点开「编辑主题」即闪退的问题（新增滑杆行误用严格校验绑定）

**v3.26.10021726 · 2026/10/02**

- 圆角小控件不透明度同步主题「界面不透明度」设置：发现页按钮、选择框、输入框、视频控制条等与弹窗、列表面板同一语义

**v3.26.10021700 · 2026/10/02**

- 修复恢复备份后书架不显示：恢复成功后回到前台立即重建列表
- 发现页书源各类按钮透明度跟随主题「界面不透明度」同步，主题变化后立即刷新

**v3.26.10021031 · 2026/10/02**

- 正式版包名变更为 io.legado.app.LegadoH，可与旧版阅读 Archive 并存安装
- 全新 LegadoH 应用图标与关于页品牌信息
- 修复 S3 云备份成功后误删 WebDAV 旧备份的数据丢失缺陷，并补充未配置 WebDAV 时的清理防护
- 导入书源/订阅源弹窗新增保留选项状态可视化，并与动作按钮区分
- 检查更新迁移至 LegadoH 仓库 Release 渠道，默认只使用 GitHub

## 阅读 Archive（继承的历史更新记录）

**第十四版 · 2026/09/17**

- 普通正文支持 EPUB 渲染：TXT 和书源正文可选择原生或 EPUB 排版，分别保存阅读设置并保留目录、书签与进度
- 新增 Reeden 高亮规则：支持导入本地 .red 文件，提供搜索、启停、排序、编辑、预览与导出
- 高亮字体与图片可从素材库选择；普通正文 EPUB 模式支持自定义页面模板（首页/续页 HTML、CSS、JS）并内置横排、竖排示例
- 统一阅读素材管理：浏览本地文件夹、导入图片字体、搜索分类、预览重命名导出，高亮规则与页面模板共用素材
- 新增网络与 DNS 设置：按功能选择 DoH 或系统 DNS，支持域名例外与测速
- 优先保证翻页流畅：扩大相邻章节预加载与页面缓存，减少重复排版；改善页面上下衔接、图片气泡显示与模板动效
- 修复高亮规则匹配错位、素材误报损坏、段评 WebView 复用影响正文等多项问题

**第十五版 · 2026/09/24**

- 新增 Minecraft、明日香、诡秘之主和哆啦 A 梦内置阅读主题，素材随应用内置
- 新增滚动模板：哆啦 A 梦的页眉、页脚和四周装饰固定，仅中央正文框滚动；分页模板支持各自保存翻页方式
- 新增独立 EPUB 加载模板，可在「我的 → 界面设置 → EPUB 加载模板」中预览、切换、复制编辑及导入导出
- 默认加载模板改为「山茶花」，移除内置「星海之门」，保留「极光航迹」；背景延伸至状态栏并适配日夜模式
- 普通正文 EPUB 模式由页面模板统一排版，隐藏不适用的原生字体、排版和页眉页脚设置
- 修复引号、反引号和段评图片被提前切到下一页、造成大片空白的问题，改善模板首页的正文空间利用
- 优化前后页快照、本地缓存与跨章预加载，减少刚开始拖动和连续翻页时的等待；精简部分主题的持续动画
- 修复滚动模板加载失败及失败后无法打开阅读菜单的问题，可在出错时打开菜单更换模板
- 优化详情页加载、刷新、目录状态及网页简介，调整定时任务入口，减少重复请求与后台资源占用

**2026/04/29**
- 优化订阅源搜索弹窗，源名称居中，搜索提示改为订阅内容
- 修复订阅源双排瀑布流图片轻微超出卡片边框的问题
- 去掉搜索页灰色遮罩，让搜索页背景更干净
- 调整正式版更新检测逻辑，后续正式版读取最新公开 release

**2026/04/27**
- 修复界面设置“毛玻璃程度”对底部导航栏实际不生效的问题
- 调整底部导航栏毛玻璃参数映射，保留液态玻璃折射和色散质感，避免只剩模糊遮罩
- 优化主页面底部留白方式，让列表内容可延伸到玻璃导航栏下方，提升真实折射效果
- 修复重启应用后底部玻璃导航栏过早绑定空内容导致折射失效的问题
- 修复启动后一段时间底部玻璃栏被延迟重绑覆盖为空采样的问题
- 优化 EPUB 阅读体验，保留章节 HTML 结构、相对图片和链接，提升复杂 EPUB 渲染兼容性
- 优化漫画阅读菜单，顶部三点进入漫画配置，底部控制改为胶囊悬浮条
- 优化 AI 搜索结果卡片与书源搜索工具

**2026/03/07**
- 优化代码，修复问题

**2026/03/03**
- 优化代码，修复问题
- 视频悬浮窗播放时进行系统媒体播放通知
- 净化规则使用js时支持调用java.log
- 代码编辑器搜索替换内容支持$符号
- 优化书架滚动位置记忆
- 增加搜索结果排序时对书籍分类信息进行判断
- 增加自动检查app更新功能

**2026/02/16**
- 优化代码，修复问题
- 让小说朗读走系统媒体播放通道
- 更新内置字典规则
- 新增java.refreshBookToc函数
- java.reLoginView函数增加deltaUp参数
- 新增@webjs:规则类型
- 文件类书源支持下载链接type指定文件后缀
- 提升购买按钮权限

**2026/01/31**
- 优化代码，修复一些问题
- 正文增加锁定反向横屏

**2026/01/28**
- 新增java.reLoginView()函数，刷新登录界面
- 书源发现支持更多丰富的按钮类型
- 新增java.refreshExplore()函数
- java.open函数支持打开登录界面
- 书源简介支持html标签包裹，显示html样式
- 书籍简介和字典支持gif动态图和svg图data链接
- 书籍简介和字典支持button按钮
- 支持源控制图片显示尺寸
- 书籍简介支持markdown语法编写
- 新增java.showBrowser函数，能进行半屏显示段评
- 支持图片链接click键，不推荐继续使用旧方式
- 支持双击响应段评图
- 新增chapter.update()函数
- 新增java.showPhoto函数
- 新增java.refreshContent()函数
- 支持订阅源启动页html用js返回空
- 提升webview函数获取js结果速度
- 其余优化与修复

**2026/01/13**
- 软件自定义背景图支持.9.png格式
- 背景图导入支持直接输入图片在线链接
- 主题分享支持在线背景图链接
- 背景图支持跟随主题切换
- 主题设置支持透明操作栏，提升图片背景视觉效果
- 支持分组封面自定义图片恢复默认
- 登录UI的select类型支持action键
- 提升内置浏览器打开速度（例：订阅源、段评 打开速度大概快100毫秒左右）
- 支持正文下划线设为虚线类型
- cache.get函数新增onlyDisk参数
- tts源支持jslib规则
- tts源登录界面新增java.clearTtsCache()函数
- 支持导出单个tts源
- 编辑tts源、字典规则、TXT目录规则时误触空白区域会提示保存
- 新增正文边缘点击阈值设置，防止曲面屏误触
- 实现订阅源的登录检查规则
- 在链接访问出错时，也能执行一次登录检查规则
- StrResponse对象支持callTime()获取响应时间
- 并发访问函数支持skipRateLimit参数，绕过源并发率限制
- 视频播放器支持记录函数调用时的播放进度
- 其余细节优化与bug修复


## **必读**
来源于fork仓库 [Luoyacheng/legado](https://github.com/Luoyacheng/legado)　  
[查看实时详细日志](https://gitee.com/lyc486/legado/commits/main)　 

【温馨提醒】 *更新前一定要做好备份，以免数据丢失！*  
* 阅读只是一个转码工具，不提供内容，第一次安装app，需要自己手动导入书源。
* 正文出现缺字漏字、内容缺失、排版错乱等情况，有可能是净化规则或简繁转换出现问题。
----

* [2025年日志](https://github.com/Luoyacheng/legado/blob/record2025/app/src/main/assets/updateLog.md)　
* [2023年日志](https://github.com/gedoor/legado/blob/record2023/app/src/main/assets/updateLog.md)　
* [2022年日志](https://github.com/gedoor/legado/blob/record2022/app/src/main/assets/updateLog.md)　
* [2021年日志](https://github.com/gedoor/legado/blob/record2021/app/src/main/assets/updateLog.md)　
