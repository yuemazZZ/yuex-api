# 源仓库法规解析规则分析（ai-hazard-inspection · legislation）

> v1.1 对齐说明（2026-12-21）：本文是对源仓库的只读调研快照；其中“chunk / pgvector / 检索尚未实现”等差距描述仅代表当时的代码现状。此后的[法规标准解析与隐患条款检索方案](法规标准解析与隐患条款检索方案.md)已将目标存储调整为 **MySQL 8.0 + Milvus**，解析定稿改为人工可编辑 Markdown，原规则引擎不作为默认主链路。
> 日期：2026-12-18 ｜ 范围：`D:\java\workspace\yhpc\ai-hazard-inspection\ccsa-modules\ccsa-biz\src\main\java\cn\axdxa\biz\legislation`
> 目的：移植前先摸清现有规则。**只读分析，未做任何移植/代码改动。**

---

## 1. 结论摘要

1. 现有法规解析是一套**成熟的、纯规则的 Markdown 条款切分引擎**：核心 `MarkdownClauseParser` 约 2339 行，配套 10 个规则工具类，41 个切分用例 + 35 个工具用例。
2. 输入只用 MinerU 的 `full.md`，**不用页码/bbox**、**不依赖 Markdown 标题标签**，层级完全由编号决定——与我们的 D2 决策一致。
3. 它不写死“X.X.X 才是条”，而是动态判定**最小可引用单元**：法律用“第X条”，标准用 `x.y.z`/`x.y.z.w`，只有 `x.y` 时 `x.y` 本身就是单元，中文列举用“（一）/一、”。
4. **条文说明合订**已处理：独立区域 `explain` 切分后，按 citePath → 唯一条号 → 节级第一条 → 多编号，**归并进正文条款的 `ClauseNode.explanation`**（1:N，多编号会复制挂到多条）；配不上的保留为独立 explain 条款，不丢。
5. **图表**按“题注抽出 → 正文引用（`表X.Y`/`图X.Y`）多对多挂到引用它的条款 → 无引用才回退物理最近条款”。但只挂在 `ClauseNode.blocks` 列表里，**没有独立的 media / ref 表**。
6. **附录整区不解析**（进入 appendix 后全部跳过，只保留正文 + 图表 + 条文说明）——与我们方案里“附录条款也要切”的表述**冲突，需先拍板**。
7. **校验/风险分**已有：7 类 BLOCK + 2 类 WARN；但风险分带 **AUTO_APPROVED（自动放行）**、抽检 10%/30% 的处置，**与我们 D4“发布前强制人工复核”冲突，必须改口径**。
8. 现有代码**没有**：任何 AI/LLM 调用、持久化实体/Mapper/表、chunk/向量/检索、强条（强制性条文）标记、关联文件（cited_doc）解析、复核工作台。这些全部是我们方案要新增的。

---

## 2. 模块盘点

路径：`cn.axdxa.biz.legislation`（Spring Boot `@Service`，除 `MineruTestController` 测试接口外无 Controller；**没有任何 Entity/Mapper/Repository**，解析结果只在内存 DTO `ParseOutcome` 中）。

| 文件 | 行数 | 作用 |
|---|---:|---|
| `service/MarkdownClauseParser.java` | 2339 | **核心切分器**：编号轴决策、区域状态机、骨架/单元、条文说明归并、校验 |
| `service/MineruParseService.java` | 601 | 解析编排：MinerU 提交/轮询/下载、规则修复、稳定性投票、兜底模型重试 |
| `service/RiskCalculator.java` | 103 | 问题 → 风险分 → 处置结论（自动放行/抽检/全量） |
| `service/MineruStorageService.java` | 182 | 产物入 OSS（mineru/{taskId}/...） |
| `remote/MineruApiClient.java` | 717 | 官方云端 API v4 客户端 |
| `utils/NumberRecognizer.java` | 422 | 行首编号识别与归一化（4 套编号体系） |
| `utils/MarkdownNormalizer.java` | 276 | 行预处理：拆行内编号、去页脚/页眉/广告噪声 |
| `utils/ClauseNumberRepairUtil.java` | 181 | 句尾条号 / 被拆开的条号修复 |
| `utils/ReferenceListRepairUtil.java` | 152 | 第 2 章“引用文件清单”丢失标准号的回填 |
| `utils/ListLabelRepairUtil.java` | 137 | 字母列表 `l)` 被读成 `1)` 的修复 |
| `utils/ContentListUtil.java` | 135 | 从 `content_list` 找被误判成 page_number 的条号（触发兜底） |
| `utils/BlockUtil.java` | 121 | 图表题注、正文引用识别、编号归一化 |
| `utils/ParseSignature.java` | 110 | 两次解析的结构签名（用于稳定性投票） |
| `utils/ListOrderRepairUtil.java` | 104 | 有序列表项顺序颠倒修复 |
| `utils/NumberGapDetector.java` | 95 | 同父级缺号检测 |
| `utils/MarkdownQualityUtil.java` | 96 | 文本完整性粗检（漏字/漏号/空槽） |
| `utils/DedupeUtil.java` | 72 | 行内同源重复（OCR 双层）去重 |
| `utils/StabilityVoter.java` | 66 | 多数投票（≥2 同签则一致） |
| `domain/*` | — | `ClauseNode` / `ParseOutcome` / `MountedBlock` / `LevelNode` / `NumberHit` / `ParseIssue` / `StabilityReport` / `RiskAssessment` 等纯 DTO |
| `enums/*` | — | `NumberAxis` / `IssueType` / `IssueSeverity` / `ReviewDecision` / `StabilityDecision` / `LawCategory` 等 |
| `controller/test/MineruTestController.java` | 529 | 仅 dev 联调接口（健康、解析、条款切分预览） |

**没有**：`@TableName` 实体、Mapper、任何 SQL/表、chunk/向量代码、LLM 客户端、`docs` 里的设计说明。

---

## 3. 解析主链路

```
MinerU 结果 ZIP
 └─ full.md（唯一文本源）
     ├─ ① ReferenceListRepairUtil.repair     第2章清单丢标准号 → 用第3章引用顺序回填
     ├─ ② ListLabelRepairUtil.repair         l) 被 OCR 成 1)
     ├─ ③ ClauseNumberRepairUtil.repair      条号跑到句尾 / “3 . 1 1” 拆开
     ├─ ④ MarkdownNormalizer.normalize       拆行内编号、剔页脚/页眉/广告/页码、去 details 注释块
     ├─ ⑤ repairDotlessNumbers               8.2.1 → 821 之类“点号全丢”，借助当前章号修复
     ├─ ⑥ mergeSplitPartTitles               OCR 把分部标题拆成两行 → 合并
     ├─ ⑦ scan                               统计各编号轴的编号集合
     ├─ ⑧ findExplainStart                   定位“条文说明”正文起点（避开目录里的同名字样）
     ├─ ⑨ decideAxis                         决定“最小可引用单元”是哪一轴
     ├─ ⑩ assemble                           区域状态机逐行切分（toc/preamble/body/explain/appendix/backmatter）
     │      ├─ BlockSink：图/表块 + 题注暂存 → bindBlocks 挂载
     │      └─ pendingIntro：章/节导语挂骨架层，不并进第一条
     ├─ ⑪ mergeExplanation                   explain 条款按编号归并到正文条款
     ├─ ⑫ validate                           IssueType 问题列表
     └─ ⑬ RiskCalculator.compute             问题 → 风险分 → 处置结论
```

`MineruParseService` 在外层还提供两件事（`legislation` 侧，不是公共模块）：

- **稳定性校验（双跑投票，默认关）**：同一输入多次解析 → `ParseSignature` 结构签名 → `StabilityVoter`（≥2 同签一致，否则最多 `stabilityMaxAttempts` 次）；仍不一致追加 `PARSE_UNSTABLE` 阻断。
- **兜底模型（默认 pipeline）**：主模型结果触发以下任一条件才重跑并择优：缺号比例高、缺失条号在 `content_list` 里是 `page_number` 块、文本完整性异常（`MarkdownQualityUtil` 空槽）、结构异常（列表/标题粘连）。采用条件：缺号不增加、正文条款不减少，且“条款更多或文本异常更少”。

> 注：这两项目前**不在我们已移植的 `axdxa-common-mineru` 里**（那里只有按失败切换兜底模型，没有双跑投票/gap 触发）。

---

## 4. 规则体系细目

### 4.1 编号轴 `NumberAxis`（12 种）

| 轴 | 深度 | 例子 | 说明 |
|---|---|---|---|
| `PART` | 0 | 子文件标题（“××十条规定”） | 0 深度新起点，隔离各自从“一、”重新编号 |
| `CN_CHAPTER` / `CN_SECTION` / `CN_ARTICLE` | 1/2/3 | 第一章 / 第一节 / 第十二条 | 法规体，`legal=true` |
| `CN_ENUM_1` / `CN_ENUM_2` | 1/2 | 一、 / （一） | 中文列举，通知/办法体 |
| `ARABIC_ITEM` | 3 | 1. / 1、 | 阿拉伯列举 |
| `STD_CHAPTER` / `STD_SECTION` / `STD_CLAUSE` / `STD_FINE` | 1/2/3/4 | 5 / 5.1 / 5.1.1 / 4.2.1.1 | 标准体，最深五级 `5.3.1.1.1` |
| `APPENDIX` | 1 | 附录 A | 进入即整区不解析 |
| `NONE` | 9 | — | 未编号 |

**`decideAxis` 优先级**：有 `CN_ARTICLE` → 条；否则取标准里出现的最细轴（FINE > CLAUSE > SECTION > CHAPTER）；否则 `CN_ENUM_2` > `CN_ENUM_1` > `ARABIC_ITEM`。这就是“最小可引用单元由文件自己决定”。

`NumberRecognizer` 归一化：中文数字转阿拉伯（“第十二条”→12）、OCR 打散点号修复（`1. 0.1` → `1.0.1`、`1. O. 2` → `1.0.2`）、只作用于行首被识别成编号的那段文本，绝不改正文里的数字。

### 4.2 预处理修复链（顺序敏感）

| # | 工具 | 触发与约束 |
|---|---|---|
| 1 | `ReferenceListRepairUtil` | 仅当第 2 章清单条目数 = 第 3 章标准号列表数、且已存在项同位置一致，才按顺序回填缺失的标准号；不猜不重排 |
| 2 | `ListLabelRepairUtil` | 已连续出现 `a)…k)` 且当前项在下一个字母位、OCR 形态易混（l↔1/I、o↔0、s↔5）才替换 |
| 3 | `ClauseNumberRepairUtil` | 句尾夹条号 + 条号正好是下一个 + 下一行是标题式文本，三条同时满足才把条号挪成独立行 |
| 4 | `MarkdownNormalizer` | 拆“句末/右括号后的行内编号”；去页脚广告、纯页码、`**12**`、重复页眉；去掉 MinerU 的 details/annotation 块 |
| 5 | dotless 修复 | 只认“当前章号 + 丢点数字”，`repairDotless` 失败的不改；修复成功行不参与章号更新 |
| 6 | 分部标题合并 | OCR 把标题拆两行且下一行后紧跟“一、”才合并 |
| 7 | `DedupeUtil` | 仅行内同源重复（公共前缀 ≥12 字且覆盖余文 ≥60%）；不碰并列结构 |
| 8 | `ListOrderRepairUtil` | 仅当一组有序列表的编号恰为连续整数、无重复且当前乱序时按编号排回 |
| 9 | 引用续行合并 `isReferenceContinuation` | 同号短尾巴、以“的”开头、以“条/款/项/目”开头且上文以“第/表/图”结尾、上文以连接词结尾；题注行不当续行 |

### 4.3 区域状态机（zone）

`toc` / `preamble` / `body` / `explain` / `appendix` / `backmatter`（另有 `PART` 层级）。

| 区域 | 进入 | 退出/行为 |
|---|---|---|
| toc | 标题命中 `目次/目录/Contents`（容忍 OCR “目目 录录”）；或正文前带引导点/页码的编号行 | 带引导点/页码的条目跳过；遇到“非目录条目”的编号行回到 `tocReturnZone` 并恢复栈；支持说明区/附录内嵌自己的目次 |
| preamble | `前言`/`引言` | 遇到真正编号行进入正文；前言里可能夹目录条目，按引导点跳过 |
| body | 默认 | — |
| explain | 命中 `条文说明`/`修订说明`/`附：条文说明`，且已出现正文（`bodyStarted` 或带点编号）防目录误判 | 清空栈、独立按同一套编号规则切；说明区内部“条文说明”字样不重复触发 |
| appendix | `附录 A` 标题、`附件 N` 标题、或正文行首直接出现 `A.0.1` 式附录条号 | **整区跳过（含表格/图片）**，直到再次出现说明区/目录/前言/后置事项标记；附件标题在正文开始前视为正文标题不进入附录 |
| backmatter | `参考文献`、`引用标准名录`、`用词说明`、`索引`、`[n] 英文条目`、说明分册封面题头 | 丢弃；若之后出现真正的标准/法规条款轴（或带子级的章）则恢复原区域与栈 |

### 4.4 骨架 vs 最小单元

- 有子级的是骨架（`hasChild`），没有子级的才是单元；`STD_FINE` 若有更深五级子条也是骨架。
- `CN_ENUM_1` 混合体：某些“一、”下带“（一）”、某些不带 → 用 `hasEnum2ChildAhead` 逐条判断，不带子项的那一节自身就是单元（不能整节丢）。
- 第 X 章 / 节导语：不预置到第一条；`pendingIntro` 挂到 `LevelNode.intro`（章导语属章层、节导语属节层）。
- `looksLikeNumberList`：正文开始前的“编号、编号、…”清单行（公告列举强条编号）不是条款。

### 4.5 条文说明归并（`mergeExplanation`）——最值得复用的一段

匹配优先级（对一个 explain 条款）：

1. `citePath` 完全相等（如 `8 > 8.2 > 8.2.1`）；
2. 条号 `clauseNo` 在正文**唯一** → 按条号匹配（兼容章号识别偏差）；
3. 说明是节级（如 `5.1`）而正文无同号 → 挂到该 `citePath` 前缀下**第一条**正文条款；
4. 多编号：`2.0.3、2.0.4` 或 `4.2.6~4.2.9`（`ExplainExtra`）→ 展开后**同时挂到所有列出条**，并从说明文本去掉多余编号前缀；
5. 匹配不到（正文漏切/缺号）→ 保留为 `sectionType=explain` 的独立条款，不静默丢；
6. 说明的章/节导语 → 挂正文对应 LevelNode 的 explanationIntro；行尾并进来的说明条号（`…为准。3.9`）用 `splitInlineExplainIntro` 拆回对应条；
7. 匹配成功：正文写入 `ClauseNode.explanation`（多段以换行拼），说明里的图/表进 `explanationBlocks`；`explanationAttachedCount` 统计归并项数。

**与我们的差异**：现有是“并入正文 clause 的一个字段”，不是独立 `NOTE` 实体；方案 v1.0 要 `NOTE` 独立成 chunk、按同号挂载。复用其匹配算法即可，落库形态要改。

### 4.6 图表

- **表格**：`isTableLine` 同时认 HTML `<table>` 与 Markdown 竖线表；`BlockSink.table()`。
- **图片**：正则 `!\[…\]\(path\)`；`BlockSink.image()`。
- **题注** `BlockUtil.parseCaption`：`^(续\s*)?(表|图)\s*编号\s*标题`；标题含 `。` 或 >80 字判为正文句子；`normalizeNo` 去空格/全角转半角/统一破折号/大写（`表3 . 0 . 4`→`3.0.4`，`A. 1`→`A.1`）。
- **题注位置启发式**：表题在表上方（后 3 非空行内有表才认）；图题在图下方（`attachFigureCaption`），或图题在前且 2 行内有图（兼容图上题下）。支持“续表/续”。
- **挂载** `bindBlocks`：
  - block 有编号 → 遍历所有正文条款，`BlockUtil.references(text, type, no)` 命中（支持 OCR 空格）就 `attachBy=reference` 挂上——**多对多**；同一 `MountedBlock` 实例被多个 clause 共享；
  - 无任何引用 → 挂物理最近 owner（`attachBy=nearest`）；
  - 无编号或 `nearest` 都无 owner → 丢弃（不落库）。
- **局限（对照我们的表）**：没有 media 唯一记录表；没有独立 ref 表（没有 `ref_text`/`char_start`/`char_end`/被引次数）；`attachBy=nearest` 把“物理归属”和“引用”混在一个列表里；`no` 只存编号数字（不带 表/图 前缀）；表格 `content` 是原始 HTML（无统一 `table_md`）；图片 `content` 是 md 相对路径（未映射 OSS）。

### 4.7 校验与风险分

`IssueType`（固定级别，调用方不能改级）：

| 级别 | 类型 | 触发 |
|---|---|---|
| BLOCK | `DUPLICATE` | 同一 citePath 重复（重号） |
| BLOCK | `NO_CLAUSE` | 没切出正文条款 |
| BLOCK | `SUSPECT_NUMBER` | 标准体系里出现裸三位以上数字条号（点号丢失 821） |
| BLOCK | `CLAUSE_COUNT_DROP` | 识别到的单元编号数 ≥10 且实际正文条款 < 60% |
| BLOCK | `CHAPTER_NO_CLAUSE` | 某章下有分节却一条正文都没切出 |
| BLOCK | `NUMBER_GAP` | 同父级缺号（`NumberGapDetector`；骨架节点算存在，不误报） |
| BLOCK | `PARSE_UNSTABLE` | 双跑投票未达成一致 |
| WARN | `TOO_SHORT` | 正文 <10 字符 |
| WARN | `TOO_LONG` | 正文 >3000 字符 |

`RiskCalculator`：`blockCount>0` → FULL_REVIEW；否则 `warnRate = 有警告的条款数 / 正文条款数`：0 → AUTO_APPROVED；<3% → SPOT_CHECK 10%；≤10% → SPOT_CHECK 30%；>10% → FULL_REVIEW。

> ⚠️ 与 D4 冲突：现有有“自动放行/抽检放行”，我们的方案是**发布前一律人工复核**；决策只能作为复核优先级参考，不能作为放行依据。

### 4.8 稳定性 / 兜底模型（源码 `MineruParseService`）

- `ParseSignature`：结构（单元轴、各区域条数、每条的 区域/条号/图表数）+ 内容（归一化正文去空白标点 + 章/节导语 + 说明导语 + 图表题注编号），**不拿全文哈希**（MinerU 标点空格抖动）。
- `StabilityVoter`：同签 ≥2 次即一致；到上限不一致 → 记 `PARSE_UNSTABLE`。
- `ContentListUtil`：从 `content_list` v1/v2 里找 `type=page_number` 的文本（如“3.19”），证明条号被 Markdown 生成器丢掉。
- `MarkdownQualityUtil`：空槽统计（“） 按照第 章规定”、“其中 项”等被吞字）。
- 兜底触发：缺号比例高 / page_number 缺号 / 文本异常 / 结构异常；主模型结果 vs 兜底结果按“缺号不增、条款不减、更完整”择优。

---

## 5. 测试覆盖

`src/test/java/cn/axdxa/biz/legislation`：16 个测试类、约 122 个 `@Test`。

| 测试类 | 用例数 | 覆盖 |
|---|---:|---|
| `MarkdownClauseParserTest` | 41 | 条文说明/目录/前言/附录/附录条号兜底/后置事项/分部/附件/多编号说明/行内条款/节导语/句尾条号/五级编号/混合层级缺号/OCR 列表等 |
| `MineruApiClientTest` | 22 | v4 协议（提交、上传、批量、任务状态、健康检查、错误码） |
| `MineruParseServiceGapFallbackTest` | 11 | 缺号/page_number/文本/结构异常触发兜底 |
| `MineruParseServicePollingTest` | 4 | 轮询/失败/超时 |
| `NumberRecognizerTest` | 4 | 编号识别/归一化 |
| `ClauseNumberRepairUtilTest` | 6 | 句尾条号/拆分条号 |
| `ReferenceListRepairUtilTest` | 4 | 清单回填 |
| `ListLabelRepairUtilTest` / `ListOrderRepairUtilTest` | 4 / 3 | OCR 列表 |
| `MarkdownNormalizerTest` / `MarkdownQualityUtilTest` | 4 / 3 | 噪声、空槽 |
| `DedupeUtilTest` / `ContentListUtilTest` | 3 / 4 | 去重、page_number |
| 其它（Storage/ParseResult/Cloud 集成 1 条 opt-in） | 2 / 6 / 1 | 入库、结果模型、真实云端（默认跳过） |

测试里沉淀了大量真实踩坑场景（目录丢引导点、附录目录、说明区自带目次、`附：条文说明` 是目录条目、附件合集、“一、”混合子项等）——这是移植时最值钱的回归资产。**注意：按你之前的要求，`src/test` 不入 Git，移植后这些测试只保留在本地。**

---

## 6. 与《法规/标准条款解析与检索方案 v1.0》对照

| 方案要素 | 现有 legislation | 判定 |
|---|---|---|
| 输入只用 full.md，不用 bbox/页码（D2） | ✅ 完全相同（“不使用页码、bbox”） | 直接沿用 |
| 编号驱动层级、不靠 `#` 标题 | ✅ | 沿用 |
| 最小可引用单元动态轴（法规/标准/列举） | ✅ `NumberAxis` + `decideAxis`；比 v1.0 里默认 `X.X.X` 更通用 | **建议采纳其轴模型**，v1.0 相应放宽 |
| 目录/前言/后置事项/内嵌目录 | ✅ 成熟 | 沿用 |
| 条文说明合订按编号对应（D1） | ✅ 归并算法完整（路径→唯一号→节级→多编号→独立保留） | 算法沿用；**落库形态改为独立 NOTE** |
| 条文说明独立 chunk | ❌ 现在并入 `ClauseNode.explanation` | 需改造（可保留 explanation 字段同时产 NOTE 列表） |
| 按条分块（D3） | ✅ 输出就是“条”（最小可引用单元） | 直接映射为 `biz_regulation_clause` |
| 图表多对多引用 | ⚠️ 有挂载（reference 多对多 + nearest 回退），但**无 media/ref 表**、无 offset、无归属与引用分离 | 需在输出之上建 media 注册表 + ref 表（可基于 `blocks`+`attachBy` 转出来） |
| 图表题注/编号识别、OCR 空格 | ✅ `BlockUtil` | 沿用 |
| 图表跨页合并、`table_md` 归整 | ❌ 未做（`content` 为原始 HTML/路径） | 新增 |
| 关联文件只到文件级、仅主表展示（D6） | ❌ 只有 `ReferenceListRepairUtil` 为修补丢号，**不产出 cited_doc** | 新增（简单正则清单即可） |
| 强条（is_mandatory） | ❌ 完全没有 | 新增（md 加粗检测 + 人工勾选） |
| 校验门禁（V1–V9：行覆盖/编号连续/媒体全登记/引用存在/说明配对） | ⚠️ 有 7 类 BLOCK：重号、缺号、数量骤降、章无条款、可疑号、无条款、不稳定；**无媒体/引用/说明配对校验** | 复用 IssueType；补齐媒体/引用/说明校验 |
| 人工复核强制（D4） | ❌ `AUTO_APPROVED` / 抽检 10%、30% 可放行 | **口径必须改**：一律人工复核，风险分只做优先级 |
| 图表 OSS 只读（D5） | `MineruStorageService` 已按 `mineru/{taskId}/...` 存原文件/md/json/图片；但 parser 不带 ossId | 需要产物清单映射 |
| chunk 组装 / Milvus 向量检索 / 检索 / 答案 citation | ❌ 全部没有 | 全部新增（存储按后续 v1.1 方案：MySQL 8.0 + Milvus） |
| AI 参与（异常兜底、检索改写、答案） | ❌ 完全没有任何 LLM 调用 | 全部新增 |
| 双跑稳定性 / 兜底模型 | ✅（源码有；我们移植的 common-mineru 没有） | 可选移植；注意额度与耗时 |
| 保留原始行号/字符偏移（可回原文） | ❌ `ClauseNode` 无行号 | 可选增强（如需条内高亮） |

---

## 7. 如果以后要移植：必须先拍板的 4 件事

1. **附录要不要解析？** 现有规则直接**丢弃整个附录区**（注释写明“产品只要正文 + 图表 + 条文说明”）。若法规条款检索需要附录里的表（很常见，如“表 B.3”），必须改这一策略；不改则附录表永远进不了向量。
2. **条文说明是“并入正文 clause.explanation”还是“独立 NOTE”？** 方案 v1.0 是独立 NOTE chunk（检索时按同号挂载）。现有 `mergeExplanation` 会删掉 explain 条款，直接沿用会丢“说明自己的编号/独立引用”。建议：保留 merge 结果，同时**把每条说明另存为 NOTE 行**（多编号说明拆成多条或加关联）。
3. **强制人工复核 vs 现有风险分自动放行**：D4 要求一律人工复核；`RiskCalculator` 的 `AUTO_APPROVED` 必须废掉（可降级为“复核优先级/抽检建议”）。
4. **是否保留双跑投票 + 兜底模型重试**：它们能显著提高准确率（源码大量测试就是为它们写的），但每次翻倍耗时/额度；我们的 `axdxa-common-mineru` 目前没有这层，需要单独决定。

## 8. 若要移植的形态建议（先不做）

- **不要重写**：把 `MarkdownClauseParser` + 10 个 utils + 相关 domain/enums + 测试整体迁入（包名 `cn.axdxa.biz.regulation.parse` 之类），改 `ccsa.` → `axdxa.` 的少量 import；
- **加适配层**：`ParseOutcome` → 我们 schema 的 `biz_regulation_clause`（BODY/NOTE 拆分）、`biz_regulation_media`（从 `MountedBlock` 建注册表，`content` 映射 OSS）、`biz_regulation_ref`（由 `attachBy=reference` 的挂载反推，必要时补 offset）；
- **补规则**：强条标记、cited_doc 抽取、媒体全登记校验、引用存在校验、说明配对校验、附录策略（若改）；
- **改门禁**：`validate` 产出的 issues 直接进我们的复核清单；去掉自动放行；
- **最后**再接 chunk 组装与向量。
- 风险：`MarkdownClauseParser` 2339 行单类、与 `ClauseNode` 强耦合，改造时尽量“包一层”少改原逻辑，避免破坏 41 个回归用例。

---

## 9. 本次未做

- 未新建/修改任何源码或测试；未移植任何文件；
- 未运行源码仓库的测试（仅静态阅读）；如需可只读跑 `mvn -o -pl ccsa-modules/ccsa-biz test -Dtest=MarkdownClauseParserTest` 验证其当前状态（需要时再说）。
