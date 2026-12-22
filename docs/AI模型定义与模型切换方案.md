# AI 模型定义与模型切换方案

> 版本：v0.2 ｜ 日期：2026-12-22 ｜ 状态：P1 已实现（2026-12-22）；P2 进行中（Spring AI 2 依赖已引入；对话网关与智能体运行时见《智能体定义与后端服务调用方案》P1，含流式；客户端对话仍待接入）。**已升级**：Spring Boot 4.2.0 + Spring AI 2.1.0 + Spring AI Alibaba Extensions 2.1.0.1；会话记忆与上下文压缩已按《智能体记忆与上下文压缩方案》P2-1 接入 Session API，长期记忆待实施。
>
> 目标：为后续 Agent 与客户端对话框提供统一的 AI 模型定义、默认参数和选型切换能力。实现位置为 `axdxa-biz` 的 `cn.axdxa.biz.ai`；P1 只落模型目录与选择基础，不实现聊天或 Agent 执行。
>
> 本方案参考了本地 `knowledge` 项目，保留其中“模型能力、会话开关、默认参数分离”的做法；不照搬其第三方模型关系表和部门参数表。
>
> P1 实施说明：三表与字典/菜单增量脚本见 `script/sql/20261222_ai_model_definition.sql`，模型类型增量（EMBEDDING / RERANK / IMAGE）见 `script/sql/20261222_ai_model_type_embedding.sql`、`script/sql/20261222_ai_model_type_rerank_image.sql`，非对话场景增量（embedding / rerank / image）见 `script/sql/20261222_ai_scene_non_chat.sql` 及对应 PostgreSQL 镜像；生产主密钥通过环境变量 `AXDXA_AI_CREDENTIAL_KEY`（Base64 编码 32 字节）注入，未配置时拒绝保存/解密凭据；dev profile 已在 `application-dev.yml` 写入本地开发密钥（仅本地联调使用，禁止用于生产或复用）。P2 起步：已引入 Spring AI 2.0.3、Spring AI Alibaba Extensions 2.0.3.0 及 OpenAI 兼容协议模块（DeepSeek / 百炼 compatible-mode，详见 §8）；连通性测试、真实对话/Agent 运行时仍未实现。

## 1. 背景与目标

后续 Agent 和客户端对话框都需要选择模型，但模型配置不能散落在业务代码、`sys_config` 或前端常量里。需要一个后台可维护、前端可安全读取、运行时能统一校验的模型目录。

本方案的目标：

1. **后台统一定义**：管理供应商接入、模型标识、能力、硬边界、默认采样参数，以及模型在各场景中的可见范围与默认项。
2. **切换只影响选型**：客户端或 Agent 通过稳定的 `modelCode` 选择模型；切换发生在两轮之间，不修改模型定义，不重写历史消息，每轮保留实际模型快照。
3. **能力与默认参数有明确归属**：联网搜索、深度思考是否可用是模型能力，本轮是否开启是请求/会话开关；温度等是模型默认值，空值不下发。
4. **兼容 Spring AI 2**：模型目录保持框架无关；P2 已引入 Spring AI 2 依赖，由接入层把模型目录和供应商协议转换为 `ChatClient` / `ChatModel`，数据库配置不会自动变成 Spring Bean。
5. **凭据安全**：API Key 只写不读、加密存储、绝不进入日志、缓存和客户端响应。

### 1.1 范围

| 做 | 不做 |
|---|---|
| 供应商、模型定义、场景挂载 3 张表 | 实际对话、Agent 执行、工具调用（P2） |
| 管理端 CRUD、凭据写入/轮换、场景配置 | 会话/消息/调用日志/用量/计费表（P1 不建） |
| 客户端模型选项、统一解析器、能力与默认参数校验 | 按部门/会员差异化参数或额度 |
| MySQL、PostgreSQL 增量脚本与菜单权限种子 | 第三方 appId 变体映射、平台搜索服务实现 |
| Spring AI 2 接入边界 | Spring AI 2 依赖与运行时（P2） |

## 2. 关键决策

| 编号 | 决策 | 说明 |
|---|---|---|
| D1 | **provider / model / scene 三层** | provider 管端点与凭据，model 管可选项、能力和默认值，scene 管每个用途入口允许的模型类型、可选范围与默认项。 |
| D2 | **能力与开关分离** | `supports_*` 只描述模型支持什么；`webSearch`、`thinking` 是本轮请求开关，默认关，服务端按能力校验。 |
| D3 | **保留 `model_type`** | 用平台领域枚举，支持 `CHAT`（对话模型）/ `EMBEDDING`（向量模型）/ `RERANK`（排序模型）/ `IMAGE`（图像模型）；每个场景只接受与用途匹配的类型；不使用 Spring AI 的类名，不用它替代能力字段。 |
| D4 | **`model_code` 与 `upstream_model` 分离** | `model_code` 是对外稳定标识、创建后不可改；`upstream_model` 才是真正发给供应商的模型名或部署名。 |
| D5 | **默认参数直接放模型表** | 只保留 `default_temperature`、`default_top_p`、`default_context_rounds`；不建部门参数表。`NULL` 表示不下发，使用供应商默认值。 |
| D6 | **凭据只写不读** | 完整 Key 只在 `credential_ciphertext`；管理端仅见掩码；解密只发生在调用网关。 |
| D7 | **不静默降级、每轮快照** | 指定模型不可用就报错并给可选列表，不自动换另一个；每轮记录实际模型、参数和开关。 |
| D8 | **Spring AI 2 放在适配层** | 模型目录不依赖 Spring AI；P2 由工厂/适配器按 `provider.protocol + model_type` 选择并构造 Spring AI 模型客户端。 |

## 3. 总体设计

```text
biz_ai_provider 1 ── n biz_ai_model 1 ── n biz_ai_model_scene
```

- **`biz_ai_provider`**：一个供应商协议端点 + 一套凭据。例如“DeepSeek 官方”“通义百炼兼容模式”。同一供应商多把 Key 就建多条 provider。
- **`biz_ai_model`**：一项可被选择、可被 Agent 引用的模型。包含对外编码、上游模型标识、`model_type`、能力、硬边界和默认调用参数。
- **`biz_ai_model_scene`**：场景可见范围及默认项。当前使用 `client_chat`（客户端对话）、`agent`（智能体）、`embedding`（向量化）、`rerank`（重排序）、`image`（图像生成）五个场景；场景码由后端枚举定义，并同步写入 `sys_dict`（`biz_ai_scene_code`）供管理端回显。
- **`model_type`**：本平台的模型大类，支持 `CHAT`（对话模型）、`EMBEDDING`（向量模型）、`RERANK`（排序模型）、`IMAGE`（图像模型）。对话场景使用 `CHAT`；其余场景分别只接受对应的 `EMBEDDING` / `RERANK` / `IMAGE`，非对话模型不参与聊天模型切换。

实现位置如下，不新建 Maven 模块：

```text
axdxa-modules/axdxa-biz/src/main/java/cn/axdxa/biz/ai/
├── controller/admin/        # AiProviderController、AiModelController
├── controller/client/       # AppAiModelController
├── domain/{entity,bo,vo}/   # 实体、入参、出参
├── mapper/                  # Mapper 接口
├── service/ + service/impl/ # 目录、解析、凭据、场景配置
└── enums/                   # 协议、场景、模型类型等
axdxa-modules/axdxa-biz/src/main/resources/mapper/ai/   # 同名 Mapper XML（空文件也要建）
```

## 4. 数据模型

### 4.1 表说明

| 表 | 职责 | 删除方式 |
|---|---|---|
| `biz_ai_provider` | 供应商协议端点与凭据 | 逻辑删除；有模型引用时禁止删除，建议停用 |
| `biz_ai_model` | 可选的模型定义 | 逻辑删除；默认模型或仍被场景使用时先处理引用 |
| `biz_ai_model_scene` | 场景可选模型及默认项 | 场景保存时整体替换、物理删除，不设 `del_flag` |

以下 DDL 为 MySQL 8.0 基线版；PostgreSQL 版字段、索引与约束一一对应，差异见 §4.5。

### 4.2 `biz_ai_provider`

```sql
CREATE TABLE `biz_ai_provider` (
  `provider_id` bigint NOT NULL COMMENT '供应商ID',
  `provider_name` varchar(100) NOT NULL COMMENT '供应商名称（管理端展示）',
  `protocol` varchar(32) NOT NULL COMMENT '协议/适配器类型（如 OPENAI_COMPATIBLE）',
  `base_url` varchar(500) NOT NULL COMMENT '接口根地址（如 https://api.deepseek.com/v1，不含具体接口路径）',
  `credential_ciphertext` text COMMENT '凭据密文包（AES-256-GCM，包含 nonce、tag、密文；仅服务端读取）',
  `credential_hint` varchar(64) NOT NULL DEFAULT '' COMMENT '凭据掩码提示（如 ****abcd，仅管理端展示）',
  `credential_key_version` varchar(64) DEFAULT NULL COMMENT '凭据加密主密钥版本（轮换用）',
  `config_json` text COMMENT '非敏感协议扩展配置（JSON，如 apiVersion、organization；禁止放密钥）',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0启用 1停用）',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '显示顺序（升序）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
  PRIMARY KEY (`provider_id`) USING BTREE,
  KEY `idx_biz_ai_provider_status_sort` (`status`, `sort_order`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 模型供应商接入配置表';
```

### 4.3 `biz_ai_model`

```sql
CREATE TABLE `biz_ai_model` (
  `model_id` bigint NOT NULL COMMENT '模型ID',
  `model_code` varchar(64) NOT NULL COMMENT '模型编码（对外稳定标识，创建后不可修改；如 deepseek-v3）',
  `model_name` varchar(100) NOT NULL COMMENT '模型展示名称（如 DeepSeek-V3）',
  `provider_id` bigint NOT NULL COMMENT '供应商ID（逻辑关联 biz_ai_provider.provider_id）',
  `upstream_model` varchar(255) NOT NULL COMMENT '供应商侧模型标识（真正发给上游的模型名/部署名）',
  `model_type` varchar(20) NOT NULL DEFAULT 'CHAT' COMMENT '模型类型（CHAT对话；EMBEDDING向量；RERANK排序；IMAGE图像）',

  -- 能力：只表示“模型支持什么”，本轮是否开启由会话/请求控制
  `supports_stream` tinyint(1) NOT NULL DEFAULT 1 COMMENT '是否支持流式输出（0否 1是）',
  `supports_tool` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否支持工具调用（0否 1是）',
  `supports_vision` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否支持图片输入（0否 1是）',
  `supports_reasoning` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否支持深度思考/推理模式（0否 1是；本轮是否开启由会话请求控制）',
  `supports_web_search` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否支持联网搜索（0否 1是；本轮是否开启由会话请求控制）',

  -- 硬边界
  `context_window` int NOT NULL COMMENT '上下文窗口上限（token）',
  `max_output_tokens` int NOT NULL COMMENT '模型允许的最大输出token数（硬上限，同时作为默认max_tokens）',

  -- 默认调用参数：NULL 表示不下发，使用供应商默认值
  `default_temperature` decimal(3,2) DEFAULT NULL COMMENT '默认温度（NULL不下发；常见0~2，具体由协议校验）',
  `default_top_p` decimal(4,3) DEFAULT NULL COMMENT '默认top_p（NULL不下发；常见0~1）',
  `default_context_rounds` int DEFAULT NULL COMMENT '默认携带历史轮数（一问一答算一轮；NULL表示仅按context_window控制）',

  `description` varchar(500) DEFAULT NULL COMMENT '模型说明（客户端选择器可见）',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0启用 1停用）',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '管理列表排序（升序）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 1删除）',

  PRIMARY KEY (`model_id`) USING BTREE,
  UNIQUE KEY `uk_biz_ai_model_code` (`model_code`) USING BTREE,
  KEY `idx_biz_ai_model_provider` (`provider_id`) USING BTREE,
  KEY `idx_biz_ai_model_type_status_sort` (`model_type`, `status`, `sort_order`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 模型定义表';
```

### 4.4 `biz_ai_model_scene`

```sql
CREATE TABLE `biz_ai_model_scene` (
  `scene_model_id` bigint NOT NULL COMMENT '场景模型关联ID',
  `scene_code` varchar(64) NOT NULL COMMENT '场景编码（client_chat/agent/embedding/rerank/image；由后端枚举维护）',
  `model_id` bigint NOT NULL COMMENT '模型ID（逻辑关联 biz_ai_model.model_id）',
  `is_default` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否该场景默认模型（0否 1是；每个场景最多一个）',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '场景内展示顺序（升序）',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`scene_model_id`) USING BTREE,
  UNIQUE KEY `uk_biz_ai_scene_model_pair` (`scene_code`, `model_id`) USING BTREE,
  KEY `idx_biz_ai_scene_model_scene_sort` (`scene_code`, `sort_order`) USING BTREE,
  KEY `idx_biz_ai_scene_model_model` (`model_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='AI 模型场景挂载表（场景可选模型及默认模型）';
```

### 4.5 关键约束与 PostgreSQL 对照

- **主键与关联**：全部使用雪花 ID（MyBatis Plus `ASSIGN_ID`），不用自增；`provider_id`、`model_id` 为逻辑关联，不建物理外键。
- **`model_code`**：全局唯一、创建后不可改，软删除后不复用；客户端选项、Agent 配置、会话都引用它。`upstream_model` 可随供应商升级调整。
- **`model_type`**：领域枚举，支持 `CHAT` / `EMBEDDING` / `RERANK` / `IMAGE`。每个场景只接受与用途匹配的类型：`client_chat`、`agent` 只接受 `CHAT`，`embedding` 只接受 `EMBEDDING`，`rerank` 只接受 `RERANK`，`image` 只接受 `IMAGE`；场景候选查询与保存校验都按该映射执行，统一解析器与客户端模型选项仍只处理 `CHAT`。保存非对话模型时会清空仅对话有意义的 `supports_*` 与采样默认参数。向量维度、批次等专有属性当前未加字段，后续接入对应能力时再补字段或拆表，不把 Spring AI 的接口类名写进数据。
- **能力与开关**：`supports_web_search`、`supports_reasoning` 只表示能力，不在模型表存“本轮是否开启”。详见 §5.3。
- **默认参数**：`default_temperature`、`default_top_p` 的 `NULL` 表示该参数不下发；`max_output_tokens` 同时作为硬上限和默认 `max_tokens`；`default_context_rounds` 为正整数，一问一答算一轮，运行时再换算成消息条数，`NULL` 表示只按 `context_window` 控制。
- **保存校验**：`model_code` 全局唯一且不可修改；`model_type` 仅允许 `CHAT` / `EMBEDDING` / `RERANK` / `IMAGE`；`upstream_model` 非空；`context_window`、`max_output_tokens` 为正整数且 `max_output_tokens <= context_window`；`default_temperature`、`default_top_p` 按协议允许范围校验；`default_context_rounds` 为正整数；模型启停或保存场景时，默认模型必须存在、启用且供应商可用。已挂载场景的模型不能直接修改模型类型，需先从场景移除。
- **场景默认**：同一 `scene_code` 最多一条 `is_default=1`，由服务层事务保证（MySQL/PostgreSQL 对部分唯一索引支持不一致，不依赖数据库方言特性）。保存场景时先校验再整体替换；停用/删除默认模型或默认模型所在供应商前，要求先更换默认。
- **缓存**：场景选项与解析结果可按 `scene_code` 缓存；provider/model/scene 写操作提交后失效。缓存中不得出现凭据明文。
- **枚举与字典**：后端枚举 `AiProviderProtocol`、`AiModelType`、`AiSceneCode`、`AiStatus` 作为校验依据；对应字典 `biz_ai_provider_protocol`、`biz_ai_model_type`、`biz_ai_scene_code`、`biz_ai_status` 由增量脚本初始化，供管理端下拉与标签展示。
- **PostgreSQL 对应**：`tinyint(1)` → `boolean`（默认值 `true/false`），`datetime` → `timestamp`，`int` → `integer`；MySQL 内联注释改为 `COMMENT ON TABLE/COLUMN`；主键名如 `pk_biz_ai_provider`、`pk_biz_ai_model`、`pk_biz_ai_model_scene`，索引/唯一约束名保持一致并保证 schema 内唯一；不使用自增或 identity。

## 5. 选择与切换

### 5.1 选择顺序

P1 统一使用 `modelCode` 作为对外选择标识，不暴露数据库 ID 或上游模型名。

**解析顺序：**

1. 本轮显式指定的 `modelCode`（Agent 还必须在自身允许模型范围内）；
2. 会话当前绑定的模型 / Agent 默认模型；
3. 场景默认模型。

新会话没有绑定项时使用场景默认；Agent 的默认模型优先于 `agent` 场景默认。客户端对话框固定使用 `client_chat` 场景，不接收客户端传入的 `scene` 参数。

`embedding`、`rerank`、`image` 三个场景用于后续向量化、重排序、图像生成能力接入时的模型范围与默认模型配置；当前统一解析器与客户端模型选项仍只处理 `client_chat`、`agent` 两个对话场景的 `CHAT` 模型，非对话场景的调用链在对应能力接入时实现。

**每轮调用前都重新校验：**

- `modelCode` 在对应场景的 `biz_ai_model_scene` 中存在；
- 模型启用、所属供应商启用；
- `model_type` 与调用方匹配（Agent 和对话框只接受 `CHAT`，`EMBEDDING` / `RERANK` / `IMAGE` 不参与解析）；
- 所需能力满足（如工具、视觉、流式）；
- 输入及输出预算不超过 `context_window` / `max_output_tokens`。

**不可用时不静默降级：**

- 当前会话绑定的模型停用、供应商停用或被移出场景，下一轮明确返回“模型不可用”及可用选项，不自动换成其他模型。
- 场景默认模型失效属于配置错误，应阻止保存/启停，运行时再做二次校验。
- 用户显式切换失败时，不改变会话已绑定的模型。

### 5.2 切换语义

- 只在两轮之间切换；正在输出的流不受影响。切换成功后，下一轮使用新模型。
- 每轮开始时记录快照：`modelCode`、`modelName`、`providerId`、`upstreamModel`、`modelType`、本次实际参数、`webSearch`、`thinking`。历史消息保留各自生成时的模型，不重写、不重标。
- 后台修改模型的 `upstream_model`、默认参数或启停状态，只影响之后的轮次；已有快照不随配置变化。
- 工具调用、图片、推理内容等结构化历史需要跨模型延续时，目标模型必须支持相应能力，且接入层能把历史无损转换成该协议的消息；不能转换时提示新开会话，不静默截断或丢弃历史。供应商私有的推理签名、原始响应字段只用于留档，不跨供应商回放。
- 默认模型变更只影响“没有显式选择、也没有会话绑定”的新场景，不自动迁移已有会话。

### 5.3 能力与开关

| 模型字段 | 含义 | 本轮如何控制 |
|---|---|---|
| `supports_web_search` | 模型/接入方式是否支持联网搜索 | 请求/会话开关 `webSearch`，默认关 |
| `supports_reasoning` | 是否支持深度思考/推理模式 | 请求/会话开关 `thinking`，默认关 |
| `supports_tool` | 是否支持工具调用 | 由 Agent 的运行配置决定；模型不具备该能力时不允许使用工具型 Agent |
| `supports_vision` | 是否支持图片输入 | 由输入内容和运行配置决定 |
| `supports_stream` | 是否支持流式输出 | 由调用方选择；不支持则走非流式 |

- 前端只在模型支持对应能力时显示开关；切换到不支持该能力的模型时必须清除或禁用旧开关，不能把旧状态带过去。
- 服务端不信任前端：请求传 `webSearch=true` 但 `supports_web_search=0`，或 `thinking=true` 但 `supports_reasoning=0`，直接拒绝或按明确的失败返回，不能静默接受。
- `webSearch`、`thinking` 只进入本轮请求和消息/运行快照，不写回模型定义；是否默认开启由前端/会话初始状态决定（默认关）。如果以后业务明确要求“模型默认开”，再增加一个 `web_search_default` 字段。
- 联网搜索的真正执行（供应商原生搜索或平台搜索工具）属于 P2 接入层/工具层；搜索服务地址、Key 等不放在模型表。模型表不预埋“原生搜索/平台搜索/搜索结果数”等模式字段。
- 始终开启思考的模型由适配器固定处理；是否给前端显示开关以本表能力配置为准。

## 6. 接口与权限

| 入口 | 接口 | 权限 / 鉴权 | 说明 |
|---|---|---|---|
| 管理端 | `/ai/provider` 列表、详情、新增、修改、删除、启停 | `ai:provider:list/query/add/edit/remove` | 供应商基础信息，不含密钥 |
| 管理端 | `PUT /ai/provider/{providerId}/credential` | `ai:provider:credential` | 写入、轮换、清除凭据；只写不读，关闭请求/响应日志 |
| 管理端 | `POST /ai/provider/{providerId}/test` | `ai:provider:test` | P2；只使用已保存配置做连通性测试 |
| 管理端 | `/ai/model` 列表、详情、新增、修改、删除、启停 | `ai:model:list/query/add/edit/remove` | 模型定义；场景绑定使用 `ai:model:edit` |
| 管理端 | `GET/PUT /ai/model/scene/{sceneCode}` | `ai:model:edit` | 查询/保存场景可选模型、默认项与排序 |
| 用户端 | `GET /client/ai/model/options` | `@SaCheckLogin` | 只返回 `client_chat` 场景中可用的模型 |

客户端选项返回白名单字段：`modelCode`、`modelName`、`description`、`supportsStream`、`supportsTool`、`supportsVision`、`supportsReasoning`、`supportsWebSearch`、`contextWindow`、`maxOutputTokens`、`isDefault`。**不返回** `providerId`、`upstreamModel`、`baseUrl`、`credentialHint`、密文和默认采样参数。

- 管理端写操作沿用 `@Log`、`@RepeatSubmit`；凭证接口不记录请求/响应参数，测试接口不返回 Key。
- 客户端接口必须显式加 `@SaCheckLogin`：当前 `/client/**` 被全局拦截器排除，漏注解会成为匿名接口。客户端不接收 `scene` 参数，不能自行选择 `agent` 场景的模型。
- P1 中所有已登录客户端用户看到同一组 `client_chat` 模型；`sys_user` 和 `app_user` 均可登录用户端。如果以后需要按会员、角色或客户端区分可见性，在场景过滤之外增加策略；不要把这套权限塞进模型表，也不要信任请求头里的 `clientid`。
- 新菜单与权限点按仓库规则写入 MySQL、PostgreSQL 增量脚本，并授予“管理员”角色；不修改 V5 全量基线脚本。P2 对话接口可增加可选 `modelCode`、`webSearch`、`thinking`，由服务端按当前场景/Agent 范围校验后写入本轮快照。

## 7. 凭据与安全

- **只写不读**：创建/修改供应商基础信息的接口不含 Key。新增和轮换走独立凭据接口；响应只返回 `hasCredential` 与掩码提示（如末 4 位），不返回完整 Key 或密文；后续编辑留空表示沿用旧凭据，另提供明确的清除/轮换动作。
- **加密存储**：使用专用凭据加密（AES-256-GCM，随机 nonce，AAD 绑定 `providerId`，密文带 `keyVersion`）；生产主密钥从环境变量/KMS 注入，无主密钥时拒绝保存/解密，不能降级明文；dev profile 在 `application-dev.yml` 保存一份本地开发密钥（仅本地联调，禁止用于生产）。现有 `mybatis-encryptor` 默认关闭、默认算法不具备 nonce/密钥版本能力，且 `@EncryptField` 会自动解密到实体，不建议直接拿来存 API Key。
- **不落日志**：`@Log` 默认保存请求和响应参数，现有排除项只覆盖密码字段。凭据写入、清除、测试接口必须关闭参数记录或只记录不含密钥的操作审计；同时已将 `apiKey` 加入全局敏感字段排除（覆盖操作日志与全局请求日志）。凭据写入接口不使用 `@RepeatSubmit`（避免把含 Key 的请求做摘要后写入 Redis），供应商返回的错误先脱敏、截断后记录，避免把 Key 回显到日志。
- **不进 `sys_config` / 不进缓存**：`sys_config` 是普通参数表且会被通用配置接口读取；AI 模型与密钥均不放入。只缓存不含密钥的目录/选项；解密只在真正发起调用的接入层局部进行。
- **服务端控制连接**：`base_url`、`protocol`、`upstream_model`、`model_type` 由后台配置；客户端只能传 `modelCode`。测试连接只接受已保存的 `providerId`，不接受任意 URL/Key；限制协议（生产使用 HTTPS），设置连接/读取超时，避免测试接口成为 SSRF 入口。
- **`config_json` 只放非敏感协议配置**；任何密钥、私有请求头、应用 Secret 必须进入 `credential_ciphertext`。

## 8. Spring AI 2 接入边界

Spring AI 2 的 Agent 主路径是 `ChatClient`（底层可由 `ChatModel` 提供），同时还有独立的 Embedding、Image、TTS、Transcription、Moderation 等模型 API。参考：[Spring AI 2.0 GA](https://spring.io/blog/2026/06/12/spring-ai-2-0-0-GA-available-now/)、[AI Concepts](https://docs.spring.io/spring-ai/reference/concepts.html)。

接入边界：

- **数据库不是 Bean 注册表**：Spring AI 不会自动读取 `biz_ai_model` 并注册 `ChatModel`。P2 由接入层（模型工厂 / 供应商适配器）按 `model_type + provider.protocol` 选择并构造 Spring AI 的 `ChatModel` / `ChatClient`，再按 `upstream_model` 和模型默认参数生成本次请求选项。
- **Agent 只引用模型编码**：后续 Agent 定义保存 `defaultModelCode` 和允许的 `modelCode` 列表，不保存供应商端点或密钥；执行时走统一解析器，再交给 Spring AI 2。每次运行记录模型和开关快照。
- **能力用于筛选与校验**：`supports_tool`、`supports_vision`、`supports_reasoning`、`supports_web_search` 决定 Agent 可否选择该模型、是否启用相关工具/选项；Spring AI 2 的 Advisor 链、记忆和工具循环属于运行框架，不写进模型表。
- **`model_type` 是领域分类**：支持 `CHAT` / `EMBEDDING` / `RERANK` / `IMAGE`，Agent 与对话框只使用 `CHAT`。非对话模型分别用于向量化、检索重排序、图像处理场景，不进入对话框切换；需要维度、批次等属性时再加字段或单独建表。`model_type` 不存 `ChatModel`/`EmbeddingModel` 等 Java 类名。
- **依赖落地（2026-12-22）**：已引入 Spring AI 2.0.3（`spring-ai-bom`）与 Spring AI Alibaba Extensions 2.0.3.0（`spring-ai-alibaba-extensions-bom`）；`axdxa-biz` 加入三个非 starter 模型模块：`spring-ai-client-chat`、`spring-ai-openai`、`spring-ai-alibaba-dashscope`。选择 2.0.x 对齐当前 Boot 4.1.4（Spring AI 2.1.x / Alibaba 2.1.x 对齐 Boot 4.2.x，待 Boot 升级后再升级）。
- **DeepSeek 走 OpenAI 兼容协议**：DeepSeek 官方接口兼容 OpenAI 协议，且平台当前 `AiProviderProtocol` 只有 `OPENAI_COMPATIBLE`，因此未引入 `spring-ai-deepseek` 原生模块，而是用 `spring-ai-openai` 统一适配 DeepSeek 与阿里云百炼 compatible-mode（按供应商 `base_url` 区分）；后续需要 DeepSeek 的 `reasoning_content`、前缀补全等原生能力时，再补原生模块与专用协议。`spring-ai-alibaba-dashscope` 保留用于百炼的 Embedding / Image / Rerank 等 OpenAI 兼容协议未覆盖的原生能力。
- **不使用 starter 自动配置**：非 starter 模型模块不会在启动阶段自动创建默认 ChatModel，避免未配置供应商 API Key 时启动失败，也避免多供应商时只能通过 `spring.ai.model.chat` 激活一个默认 ChatModel；API Key 仍从数据库加密凭据解密后由适配层手动传给客户端构造器，不写入 `application.yml`。`spring-ai-client-chat` 提供 ChatClient / Advisor 基础。
- **适配层现状（2026-12-22）**：`cn.axdxa.biz.ai.gateway.AiChatGatewayImpl` 已按 OpenAI 兼容协议实现对话网关（非流式 `json_object` 输出 + 流式 `streamChat`、超时、用量读取），仅由智能体运行时使用；客户端对话、Embedding / Rerank / Image 调用与连通性测试仍未接入，属于后续 P2 / P3 工作。
- **版本升级（2026-12-22 已完成）**：按官方对齐版本表升级 Spring Boot 4.2.0 + Spring AI 2.1.0 + Spring AI Alibaba / Extensions 2.1.0.1（2.1 起 `ChatMemory` 系 API 废弃，改用 Session API 做数据库会话记忆与内建上下文压缩）；**保留** `spring-ai-alibaba-dashscope`。Spring Boot 4.2 的 RabbitMQ starter 变更已在 `axdxa-common-mq` 适配（`spring-boot-starter-rabbitmq`）。Embedding 推荐走百炼 OpenAI 兼容模式（`spring-ai-openai` 的 `OpenAiEmbeddingModel`，`base_url` 用 compatible-mode 地址、`dimensions` 可配），仅稀疏向量 / 多模态 Embedding / 原生 Rerank 等才使用 DashScope 原生模块。详见 [智能体记忆与上下文压缩方案](智能体记忆与上下文压缩方案.md)。

## 9. 分期落地与验收

| 阶段 | 内容 |
|---|---|
| **P1：模型定义与选择基础** | 3 张表、字典、菜单权限的 MySQL/PostgreSQL 增量脚本；`cn.axdxa.biz.ai` 的实体、Mapper/XML、Service、管理端 CRUD；凭据加密与只写接口；场景配置；客户端模型选项；统一解析器；单元测试。 |
| **P2：调用与切换** | 引入 Spring AI 2 适配层；连通性测试、流式/非流式调用、工具调用；客户端对话框和 Agent 接入；按轮解析、能力/开关校验、快照；调用审计；独立流式端点（不复用现有通用 SSE，不记录消息全文）。 |
| **P3：运营能力** | 按用户/模型的用量与额度、失败切换/号池、更多协议、按会员或端的差异化可见性。 |

P1 验收重点：

1. 管理员可创建供应商、写入/轮换凭据并配置模型与场景；任何接口和日志都读不到完整 Key；无主密钥时保存/解密失败。
2. 客户端未登录访问模型选项返回未登录；登录后只看到 `client_chat` 场景内已启用且供应商可用的模型，响应不含供应商内部信息和密钥。
3. 解析器符合“显式选择 → 会话/Agent 绑定 → 场景默认”的顺序；场景不匹配、模型停用、供应商停用、类型不匹配均拒绝；不存在可用模型时返回明确错误，不自动选第一个。
4. 默认模型不可悬空；停用/删除默认模型前必须先更换；场景保存事务正确。
5. `webSearch`、`thinking` 默认关，前端只在支持时展示，切换模型后旧开关不携带；服务端对不支持的能力拒绝。
6. 每轮模型快照可追溯；切换不重写历史；模型定义修改不影响历史快照。
7. MySQL 与 PostgreSQL 增量脚本的对象、索引、注释和种子一致；菜单权限只授予管理员；编译与相关单测通过。

## 10. 与 `knowledge` 项目的取舍

`knowledge`（`knowledge-agent` / `knowledge-admin`）的可借鉴点：模型配置保存“是否深度思考、是否联网、是否支持附件”等能力；联网与思考是聊天控件上的会话开关，按请求传给后端；模型参数保持克制（温度、最大输出、上下文轮数）；每条回答记录实际模型。

不照搬的部分：

- `third_key` + `third_model_relation` 的“普通 / 联网 / 思考 / 联网思考”多套 appId 映射：属于特定供应商适配，不通用；我们用 provider + model + 协议适配器。
- 按部门维护模型参数表、公开/私有联合查询及父部门回退：P1 不建，先用模型级默认值；有实际部门差异需求再加覆盖表。
- 用 `special` 同时控制“是否特定模型”和“是否允许联网/思考”：多个字段表达同一能力且前后端判断不一致；我们只用显式 `supports_*`，服务端强制校验。
- 为个别模型硬编码温度（如特定模型强制改为 1.0）：应由默认参数空值语义和协议适配器处理。
- 密钥接口回传明文、把会话开关只存在浏览器本地：不照搬；密钥只写不读，本轮开关和模型快照由服务端保存。

## 11. 后续可调整项（不阻塞本次实现）

1. **首批供应商/协议**：默认先做 OpenAI 兼容协议适配，其他原生协议后加；如首批有非兼容接口，再纳入协议枚举。
2. **客户端模型可见性**：P1 默认所有已登录客户端用户看到同一组 `client_chat` 模型；如需按会员/角色/客户端区分，应另加策略层。
3. **P1 范围**：默认只交付定义、场景、选项和解析器；真实调用、连通性测试与对话框/Agent 接入放到 P2。

## 12. 参考资料

- [Spring AI 2.0.0 GA Available Now](https://spring.io/blog/2026/06/12/spring-ai-2-0-0-GA-available-now/)
- [Spring AI AI Concepts](https://docs.spring.io/spring-ai/reference/concepts.html)
- 本地参考项目：`knowledge`（`knowledge-agent`、`knowledge-admin`）的模型配置、部门参数与会话开关实现；本文只吸收其能力/开关分离思路，不复制其表结构。
