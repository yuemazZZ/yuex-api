# 流程模块梳理与审计修复记录（2026-12-04）

> 范围：`YueX-api` 的 `cn.yuex.biz.flow`（流程引擎 + 管理端接口）与 `YueX-front/plus-ui` 的流程页面/组件。
> 本文记录审计结论、本次已修复项、未修复项的取舍原因与后续接入清单。

---

## 1. 结论

- 引擎主干闭环可用（发起 → 按条件建链 → 待办/会签/或签 → 同意/驳回/转办 → 撤销/重提 → 事件与通知），数据模型简单、链路可读，`pick_assignee` 指定审批人、`FlowApproveValidator`/`biz_flow_item_decision` 扩展点设计合理。
- 修复前存在 5 类 P0 级问题：跨实例篡改、会签可代签、单人节点多待办不清、重提无归属校验、锁键不一致导致丢失更新；以及一批 P1（空链路僵尸实例、活配置影响在途流程、停用用户进待办、通知依赖 MQ 静默失效、只读接口越权、嵌套校验缺失等）。
- 业务接入与用户端（App）仍为零：`FlowBusinessType` 空枚举、`FlowStatusListener` 全 TODO、无 `flowView.ts`、`plus-ui-client` 无流程页面。本次不凭空造业务，只把「引擎 + 管理端」修到可安全接入的状态。

---

## 2. 本次已修复

### 2.1 引擎（`BizFlowServiceImpl`）

| 问题 | 修复 |
|------|------|
| approve/reject 用客户端 `instanceId` 定位实例，与任务可不属于同一实例（P0） | 一律以 `task.instanceId` 加载实例，并校验 `bo.instanceId` 与之一致；不一致直接报错 |
| 会签节点每行 `candidate_ids` 写全体审批人 + `isAssignee` 认候选人 → 单人可代签、可把会签一个人点完（P0） | `candidate_ids` 只对 `any` 写入；`single`/`all` 只认 `assignee_id` 本人 |
| `single` 节点解析出多人时建多条待办，首人通过后不清理其余 → 重复推进/重复通知（P0） | 新增 `handleNonAllSiblings`：`single`/`any` 处理完把同节点其余待办置「已跳过」；`all` 保留等待会签 |
| reject 对 `single` 不清理同节点待办（P0） | `handleRejectSiblings` 对 `single`/`any` 置「已跳过」、`all` 置「已撤销」 |
| 任务动作不校验实例状态 → 撤销/驳回后的残留待办仍能推进（P0） | `approve`/`reject`/`transfer` 统一 `assertInstanceRunning` |
| 重提/重新审批无归属校验，Controller 未清洗 `initiatorId`（P0） | Controller 强制 `setInitiatorId(null)`；服务层 `checkRestartPermission`：仅当前发起人或 `flow:flowInstance:edit` 管理员；管理员代重走保持原发起人 |
| `cancel(instanceId)` 与 `cancel(businessType,businessId)` 两套锁键互不排斥（P0） | 删除按业务撤销的服务方法；按业务撤销改为「先查实例 → 按 instanceId 撤销」，全动作统一实例锁 |
| 发起/重走时 `generateChain` 返回 false 被忽略，产生 0 待办僵尸实例（P1） | 返回 false 直接抛业务异常并回滚 |
| 重走保留上一轮 `pickApprover_*` 变量，可绕过「上一审批人指定」（P1） | 重走时无条件移除 `pickApprover_` 前缀变量；刷新 `start_time` |
| 按角色/表达式解析出的审批人不过滤停用/删除/散户（P1） | 新增 `filterActiveApprovers`：复用 `UserService.selectListByIds`（状态正常）+ 排除 `APP_USER`；解析为空时建链报错 |
| `toLongList` 可能产出 null 元素 → `assignee_id` 为空的死待办（P2） | 过滤 null；表达式结果为非法值时返回空并由建链报错 |
| 条件表达式/审批人表达式异常直接 500、日志无上下文（P2） | `evaluateSpel` 统一包装为 `ServiceException`，日志带表达式原文 |
| 审批拓展 `fieldName` 为空触发 DB 500（P1） | `saveTaskExts` 显式校验 |
| 会签等待时本次提交的 `variables` 被丢弃（P2） | 等待分支也合并并持久化变量 |
| `chain()` 按 `taskId` 排序，驳回回溯后链路错位（P2） | 改为 `nodeSort, taskId` |
| 撤销不清 `current_node_ids`、不处理预生成任务（P2） | 撤销清空当前节点，`PENDING` + `NOT_REACHED` 一并置「已撤销」 |
| `donePage` 不含被撤销任务（P3） | 已办状态补充 `CANCELED` |
| 实例/任务/历史列表无标题筛选；我的发起无状态/时间筛选 | `FlowQueryBo` 增加 `title/status/beginTime/endTime`；`/flow/todo`、`/flow/done` 支持标题；`/flow/initiated` 支持标题/状态/时间；实例列表支持状态/时间范围、标题改模糊 |

### 2.2 只读接口鉴权

| 接口 | 修复 |
|------|------|
| `GET /flow/chain/{instanceId}` | 新增 `checkInstanceReadable`：发起人 / 链路参与人（任务处理人、候选人、历史操作人）/ `flow:flowInstance:query` 或 `flow:flowInstance:list` 管理员 |
| `GET /flow/taskExt/instance/{id}`、`/taskExt/business/...` | 同上；按业务查时先解析实例再鉴权 |
| `GET /flow/rejectTargets/{taskId}` | 改为 `checkPendingTask`：仅当前待办处理人可查 |
| `GET /flow/taskExt/business/...` | 未找到实例时返回空列表而不是 500 |

### 2.3 管理端与配置

| 项 | 修复 |
|----|------|
| 流程实例开放 add/edit/remove（可绕过状态机、软删占 `uk_business`） | 下线增改删接口与服务方法，仅保留 list/get/export |
| 节点「活配置」可改在途实例的排序/审批人/条件 | `BizFlowNodeServiceImpl.updateByBo`：存在 `RUNNING` 实例时只允许改名称/备注；不允许改节点类型；校验审批方式/审批人类型 |
| 定义编辑可绕过版本 | `updateByBo` 拒绝带节点的编辑（必须走「新增版本」）；校验状态取值、`flowKey` 冲突 |
| 新增版本并发产生重复版本号 | `createVersion` 加 `@Lock4j(#bo.flowKey)`；名称/标识/状态缺省回填 |
| 节点仅前端传「审批节点」但后端不校验内容 | `insertNodes` 显式校验：名称、审批人类型、审批人配置、审批方式；节点类型强制为审批 |
| 发起入参缺校验（`businessType`/`businessId` 可空） | `BizFlowStartBo` 加 `@NotBlank`/`@Size`；`comment` 1000、标题 200 等补 `@Size`；`nodes`/`taskExts` 补 `@Valid` |
| 重复发起撞唯一键返回 500 | 捕获 `DuplicateKeyException` 转业务提示 |
| `reApprove` 只有 Service 没有接口 | 新增 `POST /flow/reApprove`（同样清洗 `initiatorId`） |
| 跨模块查询直接写 `sys_user` 子查询 | 新增 `UserService.selectUserIdsByNickNameLike`，流程三个列表改走通用服务 |
| 流程通知依赖 MQ，prod 关闭时静默失效（P1） | `FlowNotifyListener` 增加降级：MQ 不可用**或发送失败**时直接 `ISysMessageService` 落库 + SSE；MQ 可用时维持原异步/重试/死信 |
| 角色选择框回显要求 `system:role:query` | 新增 `GET /system/role/optionselectIgnoreDataScope`（仅登录） |

### 2.4 数据库增量脚本

`script/sql/20261204_flow_audit_fix.sql`：

- `biz_flow_instance.current_node_ids`、`biz_flow_task.candidate_ids` 放宽到 2000；
- 待办/已办/我的发起排序索引：`(assignee_id,status,assign_time)`、`(assignee_id,status,handle_time)`、`(initiator_id,start_time)`、`(status,start_time)`；
- 任务与流程定义版本的两个唯一约束以「先查重、确认无重复后再执行」的注释形式给出（存量库直接加会失败）。

### 2.5 前端（`YueX-front/plus-ui`）

> 详见最终提交说明；核心修复：
- 5 个列表 `getList` 补 `try/finally`，弹窗 `open` 补 try/catch；
- 审批人回显改 `optionSelectIgnoreDataScope`（用户/角色），消除「只有流程权限就 403」；
- 删除死文件 `views/biz/flow/components/FlowChain.vue`；实例页删除 add/edit/delete 死代码，链路构建统一走 `getFlowChain + buildChainItems`；
- 流程定义页补编辑/启停/导出、复制版本带状态/备注、节点校验；节点编辑器补上移/下移/复制、切换审批人类型清空旧配置；
- 实例页补状态/时间筛选与导出；实例列表标题改模糊；
- 待办支持 `?taskId=` 深链；首页待办点击带 taskId；
- 我的发起/详情弹窗对「已驳回/已撤销」增加「重新提交」；
- 驳回/转办二次确认；待办/已办/我的发起 `onActivated` 刷新；
- 补齐前后端类型（`pickAssignee`、`initiatorNickName`、`operatorNickName`、`createTime`）。

---

## 3. 未修复项（有意保留 / 需要业务决策）

| 项 | 原因 | 建议 |
|----|------|------|
| 业务接入（`FlowBusinessType`、`FlowStatusListener` 四分支、`FlowApproveValidator`、`flowView.ts`） | 本仓库没有业务模块，凭空实现只会是演示代码 | 按 §4 清单接入第一个业务时一并实现 |
| 用户端（App）审批 | `plus-ui-client` 为空壳，且 `app_user` 被禁止访问 `/flow/**`；需要独立设计 `/client/flow/**` + 移动端页面 | 明确是否需要移动审批后再做；注意不能复用 `currentUserIdOrDefault` 的超管兜底 |
| 超时提醒/自动通过、加签/减签、抄送、委托、已办撤回 | 属于引擎能力扩展，会改数据模型与前端交互 | 按业务优先级分批；超时提醒可先用 SnailJob 扫 `assign_time` 发站内信 |
| 并行网关/条件分支画布 | 当前引擎只支持「节点级条件 + 顺序流」，没有网关模型；先做画布会画出跑不了的分支 | 先做节点排序 + 条件表达式校验/试算；确有并行需求再引入网关节点 |
| 会签子任务模型 | 当前「一人一条任务」+ `candidate_ids` 的模型已修复代签问题，但会签意见汇总/中途加签仍不支持 | 若会签场景复杂，升级为「节点实例 + 子任务」模型 |
| 乐观锁 `@Version` | 已用「统一实例锁 + 动作前状态校验」解决并发丢失更新；加版本列需要全量实例更新点改造 | 后续可加 `version` 列与条件更新作为第二道保险 |
| SpEL 沙箱/白名单 | 条件与审批人表达式依赖 `#Bean.method()` 能力（管理端配置），改成白名单会削弱现有能力且需要梳理允许调用的 Bean 清单 | 已改为异常统一包装并记录表达式原文；生产环境建议限制 `flow:flowDefinition:edit` 权限并审计表达式变更 |
| 唯一约束（任务/版本） | 存量库可能有重复数据，直接加会失败 | 按脚本末尾 SQL 查重清理后手工加 |
| 统计/监控看板 | 无需求定义与统计接口 | 基于 `biz_flow_task.assign_time/handle_time`、`biz_flow_history` 做接口后再做页面；首页现有三张图仍是 mock |
| 审批附件/签名的前端入口 | 后端 `taskExts` 已支持并有查询接口，前端尚未接 | 在动作弹窗加 Upload/签名组件，按 `fieldName/fieldType` 约定提交 |
| 通知幂等/outbox | 单机模板，MQ 降级 + 落库已够用；生产级需要 outbox 表与补偿 Job | 上生产前按需补 |
| 昵称翻译 N+1 | 改动面涉及翻译框架，收益中等 | 列表改为批量回填昵称，去掉序列化期逐行翻译 |

---

## 4. 业务接入清单（接入第一个业务时照做）

后端：

1. `FlowBusinessType` 增加枚举值，并补字典 `biz_flow_business_type`（前端下拉依赖它）；
2. `FlowStatusListener` 四个分支按 `businessType` 分发到业务 Service 的 `updateStatusFromFlow(businessId, status)`，按 `instanceId + status` 幂等；
3. 需要逐条审批时实现 `FlowApproveValidator`，并暴露判定接口（写 `biz_flow_item_decision`）；
4. 业务发起前校验「当前人是否有该记录的发起权」（引擎不感知业务归属）；
5. 业务表增加 `flow_instance_id` / `flow_status`（或通过 `queryInstanceStatus` 回查）；
6. `start/resubmit` 前组装 `variables`：条件表达式要用的字段（金额、类型、部门等）。

前端：

1. 业务详情页加「发起审批 / 重新提交」按钮，调 `startFlow` / `resubmitFlow`（API 已封装）；
2. 业务模块目录下新增 `flowView.ts`，`registerBusinessView(businessType, defineAsyncComponent(...))`，组件只接受 `businessId`（字符串）；
3. 业务详情页用 `FlowViewDialog` 看进度、`RejectInfoDialog` 看驳回原因（注意：这两个组件依赖的按业务查实例接口尚未提供，接入时一并补 `GET /flow/instance/byBusiness`）；
4. 消息 `pcUrl` 精确到业务详情 + taskId。

验收：发起 → 待办提醒 → 同意/驳回（含会签、或签、指定下一审批人）→ 重提/撤销 → 通过后业务状态回写 → 消息跳转，全链路走通；并发双点、跨实例传参、越权读取三类用例不通过。

---

## 5. 演示数据（2026-12-04 已写入开发库）

脚本：[`script/demo/20261204_all_demo.sql`](../script/demo/20261204_all_demo.sql) 的**第一部分**（演示数据独立目录，仅开发/演示环境执行，不随主库 SQL 一起安装；该文件同时包含 AI 知识库演示数据）。

| 项 | 内容 |
|---|---|
| 角色 | `普通用户`（`role_key=normal_user`，数据权限=仅本人） |
| 菜单 | 流程管理（我的待办/我的已办/我的发起）+ 消息通知；**没有任何 `flow:*` 按钮权限** |
| 测试账号 | `flowtest / flowtest2 / flowtest3`，密码均为 `Flow@123456`（`sys_user`，均已授予上述角色） |
| 流程定义 1 | `请假审批`（`flow_key=leave`）：开始 → 直属主管审批（角色）→ 人事审批（角色）→ 结束 |
| 流程定义 2 | `请假审批（会签/或签演示）`（`flow_key=leave_sign`）：开始 → 部门会签（all，3 人全部通过）→ 人事或签（any，任一人通过）→ 结束 |
| 演示实例 A | 「管理员请假 3 天」进行中，直属主管待办在 `flowtest` 名下（测待办/同意/驳回/转办） |
| 演示实例 B | 「流程测试员请假 1 天」已驳回，`flowtest` 为发起人（测我的已办、查看链路、重新提交） |
| 演示实例 C | 「会签演示」进行中：部门会签 1/3 已通过，待 `flowtest2`、`flowtest3` 继续会签 |
| 演示实例 D | 「或签演示」进行中：部门会签 3/3 已通过，`flowtest/flowtest2/flowtest3` 各有一条「人事或签」待办 |
| 演示实例 E | 「或签演示」已完成：`flowtest` 通过，`flowtest2/flowtest3` 置为已跳过，可看或签结果 |
| 字典 | `biz_flow_business_type` 增加 `leave → 请假审批`（列表业务类型可正常显示） |

**会签 / 或签怎么测**

1. 用 `flowtest2` 登录，我的待办能看到「部门会签」和「人事或签」各一条；
2. 打开实例 C（会签演示）点「处理 → 同意」：部门会签仍显示 1 人待办，流程不前进；
3. 用 `flowtest3` 登录同意同一条会签任务：部门会签 3/3 通过，流程自动创建「人事或签」待办（3 人都有）；
4. 任意一人（如 `flowtest2`）同意「人事或签」：流程通过，另外两条任务变为「已跳过」；
5. 或签也可直接用演示实例 D：三人都有待办，任一人同意即通过，其余置为已跳过。

> 审批人配置里的角色/用户 ID 以**字符串**形式存储（如 `["2100000000000000101"]`），避免前端 `JSON.parse` 把 19 位雪花 ID 当 Number 解析时精度截断、导致节点详情只显示 ID 不显示名称；前端 `parseApproverConfigIds` 也会兼容历史 numeric 配置。

> 审批任务拓展演示：会签实例的 `task 241` 同时挂了 **json / image / file / text** 四种类型，点击「会签演示」链路里的「部门会签」节点 → 详情即可验证四种渲染；图片与附件素材在 `plus-ui/public/demo/`（`leave-photo.png`、`leave-request.txt`）。生产环境附件应是 OSS 返回的绝对 URL。

已通过 API 实测：会签两人同意后仍未推进、第三人同意后才生成或签待办；或签一人同意后流程通过，其余任务状态为「已跳过」。验证后已重跑种子脚本，全部演示实例恢复到上表初始状态。

> 通知说明：当前 dev 的 MQ 指向 `192.168.101.60`，若 broker 不可达，MQ 发送失败后新版监听器会降级落库 `sys_message`；未重启后端时仍是旧逻辑，通知可能只发到 MQ 而不落库。

## 6. 验收步骤

1. `mvn -pl yuex-modules/yuex-biz -am -DskipTests compile` 通过；
2. `cd YueX-front/plus-ui && npm run build:prod` 通过；
3. 存量库执行 `script/sql/20261204_flow_audit_fix.sql`（先备份）；
4. 手工回归：
   - 单人节点配多个审批人：一人通过后其余待办消失，流程只前进一步；
   - 会签节点：其他人不能处理非本人任务；全部通过才前进；
   - 撤销后原待办点同意 → 报「流程当前状态不允许该操作」；
   - 驳回至开始 → 我的发起出现「重新提交」→ 重提后链路正常、上一轮 `pickApprover_` 不生效；
   - 任意用户直接调 `/flow/chain/{别人的实例}` → 403（无权查看）；
   - `mq.enabled=false` 下审批 → `sys_message` 有新消息、SSE 可收到。
