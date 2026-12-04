# 业务待办模块方案 v2（2026-12-04）

> **v2 调整说明**：按评审意见收窄——去掉「转办 / 改派 / 代办 / 催办 / 处理中状态」；完成只能由处理人本人操作；新增「业务侧处理完成后同步关闭待办」的单向口子，不做双向同步、不做定时对账。
> 范围：`YueX-api` 新增 `cn.yuex.biz.todo` + `YueX-front/plus-ui` 管理端页面。
> 定位：独立的业务待办表，与审批流 `biz_flow_task` 完全无关。

---

## 1. 方案结论

1. **建独立的 `biz_todo` 表**，待办有完整生命周期（待处理 → 已完成 / 已取消），不依赖任何业务表。
2. **处理动作只有一个：本人完成**。没有转办、改派、代完成、催办；创建人只在管理侧做新建/指派/取消/删除（终态归档）。
3. **"别处处理了也能同步过来"** 分两种，别混：
   - 同一个待办从另一个入口（首页、消息深链、以后 App）操作——**同一张表同一份状态，天然一致，不需要任何机制**；
   - 另一个业务模块把这件事处理了——业务侧在完成处**调一行** `syncByBusiness(businessType, businessId, operatorId, reason)`，把关联的未完成待办置为已完成。**单向、幂等、同事务**，不监听、不扫表、不反向重开。
4. 同步关闭后，待办**从「我的待办」消失**（默认保留完成记录供管理端追溯；若要彻底不见，改成逻辑删除即可，一行差异）。
5. 手工创建的待办没有业务键，所以不存在"别处业务处理"可同步；它只能由本人完成或创建人取消——这是由数据来源决定的，不是遗漏。

**工时**：后端 2.5 人日，前端 2 人日，联调验收 0.5 人日，合计约 **5 人日**。

---

## 2. 目标与边界

### 2.1 本期能力

| 能力 | 说明 |
|------|------|
| 新建/批量指派 | 标题、内容、类型、优先级、截止时间；一次指派给 1~50 人，按人拆成多条、共享 `batch_id` |
| 我的待办 | 仅当前登录人的**未完成**待办；按优先级/关键词/超期筛选；统计卡片；**完成**（唯一处理动作）；查看详情与流转记录 |
| 待办管理 | 创建人查看自己创建的全部待办；编辑、取消、删除（终态）、导出 |
| 完成回告 | 本人完成后通知创建人（创建人=本人时不发） |
| 业务同步关闭 | 业务侧处理完成后调一行，把带业务键的未完成待办置为已完成并移出「我的待办」 |
| 超期 | 按 `deadline` 实时计算并高亮，支持"仅看超期"筛选；不做自动推送 |

### 2.2 本期不做

- 转办 / 改派 / 代完成 / 加签 / 催办 / 自动超期提醒；
- 处理中状态（只有待处理、已完成、已取消）；
- 业务撤销后把已完成待办改回待处理（不做双向同步）；
- 监听业务表、定时对账扫描、binlog/触发器；
- 附件、评论、子任务、部门/角色候选认领；
- 用户端（`/client/**` + `plus-ui-client`）。

### 2.3 与审批流待办的关系

- 完全独立：`biz_todo` 与 `biz_flow_task` 互不写入，入口分别在「业务待办」和「流程管理」两个菜单下。
- 如果以后要在首页合并展示，用只读聚合接口即可，不要把两种状态机塞进一张表。

---

## 3. 角色与权限

| 角色 | 能做什么 | 权限 |
|------|----------|------|
| 处理人（任意登录用户） | 看「我的待办」、完成、看详情与流转记录 | 仅登录 + 对象级校验本人 |
| 创建人 | 新建/批量指派、编辑、取消、删除（终态）、导出 | `biz:todo:add/edit/cancel/remove/export`（由管理员分配） |
| 管理员 | 查看全部待办、代创建人执行管理动作 | 超级管理员直接放行；其余按 `biz:todo:*` |
| 业务模块（内部调用） | 业务处理完成后同步关闭关联待办 | 服务方法调用，不暴露给普通用户 |

> 关键约束：**没有任何人能替处理人"完成"待办**。管理员可以取消/删除（管理动作），但不能把别人的待办点成已完成；业务同步关闭是"系统反映业务结果"，不是人工代完成。

---

## 4. 状态机与业务规则

```
  新建 ──▶ 待处理(0) ──本人完成──▶ 已完成(1)
              │
              └──创建人取消 / 业务同步关闭──▶ 已完成(1) 或 已取消(2)
```

| 规则 | 说明 |
|------|------|
| 状态 | `0待处理 / 1已完成 / 2已取消`，字典 `biz_todo_status` |
| 完成 | 只有 `assignee_id == 当前登录人` 且状态为 0 时可完成；可填完成说明 |
| 取消 | 仅创建人/管理员，状态 0 时；必须填原因；用于派错、作废 |
| 删除 | 仅创建人/管理员，且仅终态（1/2）；逻辑删除归档，未终态必须先取消 |
| 编辑 | 仅创建人/管理员，状态 0；可改标题/内容/类型/优先级/截止时间；**不允许改处理人**（要换人只能取消后重发，避免"转办"语义） |
| 超期 | 派生：`deadline is not null && deadline < now() && status = 0`；不落库 |
| 终态 | 已完成/已取消不可再变更 |
| 完成方式 | `complete_way`：`1本人完成` / `2业务同步关闭`，便于管理端区分 |

---

## 5. 数据模型

### 5.1 `biz_todo`（业务待办）

```sql
CREATE TABLE `biz_todo` (
  `todo_id`         bigint        NOT NULL                  COMMENT '待办ID',
  `title`           varchar(200)  NOT NULL                  COMMENT '待办标题',
  `content`         varchar(2000)           DEFAULT NULL     COMMENT '待办内容',
  `todo_type`       varchar(32)   NOT NULL DEFAULT 'task'   COMMENT '待办类型（字典 biz_todo_type）',
  `priority`        char(1)       NOT NULL DEFAULT '1'      COMMENT '优先级（0低 1中 2高 3紧急，字典 biz_todo_priority）',
  `status`          char(1)       NOT NULL DEFAULT '0'      COMMENT '状态（0待处理 1已完成 2已取消，字典 biz_todo_status）',
  `source`          char(1)       NOT NULL DEFAULT '1'      COMMENT '来源（1手动创建 2业务生成 3系统导入）',
  `business_type`   varchar(32)            DEFAULT NULL     COMMENT '关联业务类型（业务生成的待办才有）',
  `business_id`     varchar(64)            DEFAULT NULL     COMMENT '关联业务ID（业务生成的待办才有）',
  `batch_id`        bigint                 DEFAULT NULL     COMMENT '批量指派批次ID（同一次批量创建共享）',
  `assignee_id`     bigint        NOT NULL                  COMMENT '处理人ID（唯一能完成的人）',
  `deadline`        datetime               DEFAULT NULL     COMMENT '截止时间（为空表示不限）',
  `complete_time`   datetime               DEFAULT NULL     COMMENT '完成时间',
  `complete_way`    char(1)                DEFAULT NULL     COMMENT '完成方式（1本人完成 2业务同步关闭）',
  `complete_remark` varchar(500)           DEFAULT NULL     COMMENT '完成说明',
  `cancel_time`     datetime               DEFAULT NULL     COMMENT '取消时间',
  `cancel_reason`   varchar(500)           DEFAULT NULL     COMMENT '取消原因',
  `del_flag`        char(1)       NOT NULL DEFAULT '0'      COMMENT '删除标志（0存在 1删除）',
  `create_dept`     bigint                 DEFAULT NULL     COMMENT '创建部门',
  `create_by`       bigint                 DEFAULT NULL     COMMENT '创建人ID',
  `create_time`     datetime               DEFAULT NULL     COMMENT '创建时间',
  `update_by`       bigint                 DEFAULT NULL     COMMENT '更新人ID',
  `update_time`     datetime               DEFAULT NULL     COMMENT '更新时间',
  PRIMARY KEY (`todo_id`) USING BTREE,
  KEY `idx_assignee_status` (`assignee_id`, `status`, `deadline`) USING BTREE,
  KEY `idx_creator` (`create_by`, `create_time`) USING BTREE,
  KEY `idx_business` (`business_type`, `business_id`) USING BTREE,
  KEY `idx_batch` (`batch_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='业务待办表';
```

字段说明：

- `business_type + business_id`：同步关闭的查找键。**手工待办这两个字段为空**，因此手工待办不存在"别处业务处理"可同步，只能本人完成或创建人取消。
- 不建 `assignee_dept_id`、`todo_no`：v1 不需要；需要时增量脚本 `ALTER TABLE` 补。
- `create_by` 即创建人，复用 `BaseEntity` 自动填充。

### 5.2 `biz_todo_log`（流转记录）

```sql
CREATE TABLE `biz_todo_log` (
  `log_id`       bigint        NOT NULL                  COMMENT '日志ID',
  `todo_id`      bigint        NOT NULL                  COMMENT '待办ID',
  `action`       varchar(32)   NOT NULL                  COMMENT '动作（create/complete/sync/cancel/update，字典 biz_todo_action）',
  `operator_id`  bigint        NOT NULL                  COMMENT '操作人ID（同步时为业务侧传入的操作人，无则 0）',
  `content`      varchar(1000)          DEFAULT NULL     COMMENT '说明/意见/原因',
  `del_flag`     char(1)       NOT NULL DEFAULT '0'      COMMENT '删除标志（0存在 1删除）',
  `create_dept`  bigint                 DEFAULT NULL     COMMENT '创建部门',
  `create_by`    bigint                 DEFAULT NULL     COMMENT '创建人ID',
  `create_time`  datetime               DEFAULT NULL     COMMENT '创建时间',
  `update_by`    bigint                 DEFAULT NULL     COMMENT '更新人ID',
  `update_time`  datetime               DEFAULT NULL     COMMENT '更新时间',
  PRIMARY KEY (`log_id`) USING BTREE,
  KEY `idx_todo` (`todo_id`, `create_time`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci ROW_FORMAT=DYNAMIC COMMENT='业务待办流转记录表';
```

### 5.3 枚举（`cn.yuex.biz.todo.enums`）

| 枚举 | 取值 |
|------|------|
| `TodoStatus` | `PENDING("0","待处理")` / `COMPLETED("1","已完成")` / `CANCELED("2","已取消")` |
| `TodoPriority` | `LOW("0","低")` / `MEDIUM("1","中")` / `HIGH("2","高")` / `URGENT("3","紧急")` |
| `TodoCompleteWay` | `SELF("1","本人完成")` / `BUSINESS_SYNC("2","业务同步关闭")` |
| `TodoAction` | `CREATE` / `COMPLETE` / `SYNC` / `CANCEL` / `UPDATE` |
| `TodoSource` | `MANUAL("1","手动创建")` / `BUSINESS("2","业务生成")` / `IMPORT("3","系统导入")` |

按项目规则同步 `README.md`「枚举类」表格。

---

## 6. 接口设计

前缀 `/biz/todo`。`我的待办/完成`仅登录 + 对象级校验；管理类按 `biz:todo:*` 权限。

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | `/biz/todo/my` | 登录 | 我的未完成待办分页（`priority/keyword/overdueOnly/deadlineBegin/deadlineEnd`），固定 `status=0` |
| GET | `/biz/todo/my/stats` | 登录 | 待处理数、今日到期、已超期、本周完成 |
| GET | `/biz/todo/getInfo/{todoId}` | 登录 + 对象级 | 详情（含昵称、是否超期、流转记录） |
| POST | `/biz/todo/complete` | 登录 + 本人 | 完成（body：`todoId`、`remark`） |
| GET | `/biz/todo/list` | `biz:todo:list` | 管理分页（超管全部；其余仅本人创建） |
| POST | `/biz/todo/add` | `biz:todo:add` | 新建/批量指派（`assigneeIds` 1~50） |
| PUT | `/biz/todo/edit` | `biz:todo:edit` | 编辑（仅创建人/管理员，状态 0） |
| DELETE | `/biz/todo/remove/{todoIds}` | `biz:todo:remove` | 删除（仅终态，逻辑删除） |
| POST | `/biz/todo/cancel` | `biz:todo:cancel` | 取消（body：`todoId`、`reason`） |
| GET | `/biz/todo/export` | `biz:todo:export` | 导出（与 `/list` 同范围） |

> **业务同步关闭不暴露 REST 接口**：同模块直接注入 `IBizTodoService` 调用；若以后有跨应用调用，再加带内部鉴权的 `POST /biz/todo/sync`，不在 v1。

### 6.1 关键 BO/VO

- `BizTodoBo`（新增/编辑）：`todoId`（编辑必填）、`title`、`content`、`todoType`、`priority`、`deadline`、`assigneeIds`（新增必填）。
- `BizTodoQueryBo`：`status`（管理端）、`priority`、`keyword`、`overdueOnly`、`deadlineBegin`、`deadlineEnd`。
- `BizTodoVo`：主表字段 + `assigneeNickName`、`creatorNickName`、`overdue`。
- `BizTodoDetailVo`：`BizTodoVo` + `logs`。
- `BizTodoStatsVo`：`pendingCount`、`todayDueCount`、`overdueCount`、`weekCompletedCount`。
- `BizTodoCompleteBo`：`todoId`、`remark`。

校验：标题 `@NotBlank @Size(max=200)`；内容 `@Size(max=2000)`；`priority` 用 `@DictPattern(dictType="biz_todo_priority")`；`assigneeIds` `@NotEmpty @Size(max=50)`。

---

## 7. 后端实现

### 7.1 包结构

```
yuex-modules/yuex-biz/src/main/java/cn/yuex/biz/todo/
├── constant/TodoNotifyConstants.java
├── controller/admin/BizTodoController.java
├── domain/BizTodo.java / BizTodoLog.java
├── domain/bo/BizTodoBo.java / BizTodoQueryBo.java / BizTodoCompleteBo.java / BizTodoCancelBo.java
├── domain/vo/BizTodoVo.java / BizTodoDetailVo.java / BizTodoLogVo.java / BizTodoStatsVo.java
├── enums/TodoStatus.java / TodoPriority.java / TodoCompleteWay.java / TodoAction.java / TodoSource.java
├── event/TodoAssignedEvent.java / TodoStatusEvent.java / TodoNotifyListener.java
├── mapper/BizTodoMapper.java / BizTodoLogMapper.java
├── service/IBizTodoService.java / IBizTodoLogService.java
└── service/impl/BizTodoServiceImpl.java / BizTodoLogServiceImpl.java

yuex-modules/yuex-biz/src/main/resources/mapper/todo/
├── BizTodoMapper.xml        # 统计 SQL（条件聚合）
└── BizTodoLogMapper.xml     # 空壳占位
```

依赖：只用 `UserService` 批量查昵称/校验用户，不 JOIN `sys_user`；不需要新 Maven 依赖。

### 7.2 核心动作

**新增/批量指派**（`@Transactional` + `@RepeatSubmit`）：

1. 校验 `assigneeIds`：去重、1~50、`UserService.selectListByIds` 回查，过滤停用与 `app_user`，为空报错；
2. 生成批次号 `batchId`；逐人插入 `biz_todo`（`status=0`、`source=1`）；
3. 逐条写 `biz_todo_log`（`action=create`）；
4. 事务内发布 `TodoAssignedEvent`，监听器 `AFTER_COMMIT` 发站内信。

**我的待办**：`assignee_id = LoginHelper.getUserId()` 强制，固定 `status='0'`；排序未完成优先（状态只有 0，实际按 `deadline asc nulls last`、`create_time desc`）；`overdueOnly` 转 `deadline is not null and deadline < now()`；昵称用 `UserService.selectUserNicksByIds` 批量回填，避免 N+1。

**完成**（`@Lock4j(keys="#bo.todoId")`）：

- 校验存在、`assignee_id == 当前人`、`status='0'`；
- 条件更新：
  ```sql
  UPDATE biz_todo
  SET status='1', complete_time=NOW(), complete_way='1',
      complete_remark=#{remark}, update_by=#{userId}, update_time=NOW()
  WHERE todo_id=#{todoId} AND status='0' AND del_flag='0'
  ```
- 影响行数 0 → 抛 `ServiceException("待办状态已变更，请刷新")`；
- 写日志（`complete`）；发布 `TodoStatusEvent` 回告创建人（创建人=本人时跳过）。

**取消**：创建人/`biz:todo:cancel`；仅状态 0；写 `cancel_time/cancel_reason` + 日志；通知处理人（操作人=处理人时跳过）。

**编辑/删除**：编辑仅状态 0，不允许改处理人；删除仅状态 1/2，逻辑删除。

### 7.3 业务侧同步关闭（重点）

**场景**：业务模块（或流程）在处理完成时，把这件事对应的待办关掉，避免「业务做完了、待办还挂着」。

**契约**：

```java
/**
 * 业务侧处理完成后，同步关闭关联的未完成待办（单向、幂等）
 *
 * <p>只处理 business_type + business_id 命中且 status='0' 的待办：置为已完成，
 * 记录完成时间与完成方式（业务同步关闭）。不删除记录（管理端可追溯），
 * 关闭后不再出现在「我的待办」。</p>
 *
 * <p>不做反向操作：业务撤销/重开不会把已完成待办改回待处理；需要重新待办时由业务侧
 * 再次调用 {@link #createByBusiness} 生成新的一条（同一业务键存在未完成待办时跳过）。</p>
 *
 * @param businessType 业务类型（与待办 business_type 一致）
 * @param businessId   业务ID（与待办 business_id 一致）
 * @param operatorId   触发同步的操作人ID（业务侧传入；无登录态时传业务操作人）
 * @param reason       同步说明，写入完成说明与流转记录
 * @return 实际关闭的待办条数（0 表示没有未完成待办，属正常情况）
 */
int syncByBusiness(String businessType, String businessId, Long operatorId, String reason);
```

实现要点（都很轻）：

1. **同事务**：业务侧在自己的处理事务里调用；同一数据源，业务回滚则待办关闭一起回滚，不会出现"业务没成功、待办却关了"；
2. **条件更新**：`where business_type=? and business_id=? and status='0' and del_flag='0'`，天然幂等，重复调用第二次返回 0；
3. **不抛"未找到"**：没有关联待办/已关闭，直接返回 0，不打断业务；
4. **不反向**：已完成的待办不因业务撤销而重新打开——需要待办时由业务重新生成，避免双向状态同步；
5. **不发通知**：业务侧通常已经发过结果通知，避免重复打扰；只写一条 `sync` 流转记录；
6. **完成方式**：`complete_way='2'`，管理端可区分"本人完成"和"业务同步关闭"。

**调用示例**（业务模块的处理方法里，加一行）：

```java
// 业务侧处理完成：如整改单提交完成、合同审批通过
rectifyOrderService.finish(orderId);
// 同一事务内顺手关闭关联待办；没有关联待办时返回 0，不影响业务
todoService.syncByBusiness("rectify", String.valueOf(orderId), LoginHelper.getUserId(), "整改已处理");
```

**手工待办怎么办**：手工待办没有 `business_type/business_id`，没有"别处业务处理"可同步；本人点完成、创建人取消，这是符合预期的。如果以后某类手工待办也需要同步，创建时带上业务键即可（管理端不开放手填业务键，由业务侧 `createByBusiness` 创建）。

**业务生成待办（配套方法，v1 可先不接调用方）**：

```java
/**
 * 业务侧生成待办（幂等：同一业务键已存在未完成待办时跳过）
 * @return 实际创建的待办条数
 */
int createByBusiness(BizTodoBizCreateBo bo);
```

- `@Lock4j(keys={"#bo.businessType", "#bo.businessId"})` 防止并发重复生成；
- 创建时写入 `source='2'`、`business_type/business_id`、处理人集合；
- 同一业务键只有一批未完成待办；全部关闭后允许再次生成（如新一轮整改）。

### 7.4 并发、安全、性能

| 项 | 做法 |
|----|------|
| 重复提交 | 写接口 `@RepeatSubmit()` |
| 并发完成 | `@Lock4j(todoId)` + 条件更新 `where status='0'`，0 行→业务异常 |
| 并发同步/完成 | 同一条件更新，先到先得，后到返回 0/提示状态已变更 |
| 越权完成 | 只认 `assignee_id == LoginHelper.getUserId()` |
| 越权读详情 | 处理人 / 创建人 / `biz:todo:query` / 超管，其余 403 |
| 管理列表范围 | 超管全部；其余 `create_by = 当前人` |
| 处理人合法性 | 启用中的 `sys_user`，排除 `app_user` |
| 批量上限 | 一次最多 50 人，防止误操作刷消息 |
| 列表性能 | 昵称批量回填；索引 `(assignee_id,status,deadline)`、`(business_type,business_id)` |
| 统计 | 单条条件聚合 SQL，不发多次 count |

---

## 8. 前端实现

```
src/api/biz/todo/index.ts + types.ts
src/views/biz/todo/myTodo/index.vue          # 我的待办
src/views/biz/todo/todoManage/index.vue      # 待办管理
src/views/biz/todo/components/TodoFormDialog.vue     # 新建/批量/编辑
src/views/biz/todo/components/TodoDetailDrawer.vue   # 详情 + 流转时间线
src/views/biz/todo/components/CompleteDialog.vue     # 完成说明
```

- **我的待办**：顶部统计卡（待处理/今日到期/已超期/本周完成）；筛选（优先级、关键词、仅超期、截止范围）；表格（标题、优先级、截止时间+超期红标、创建人）；操作只有「完成」「详情」。完成后行消失。
- **待办管理**：筛选（关键词、状态、优先级、创建时间）；表格 + 新建/批量、编辑、取消、删除、导出；详情抽屉显示流转记录。
- 新建/编辑弹窗：标题、类型、优先级、截止时间、处理人（`UserSelect` 多选/单选）、内容；**没有转派/改派入口**。
- 深链：`/biz/todo/myTodo?todoId=xxx` 自动打开详情（照搬 `flowTodo` 的 `pendingTaskId` 处理，兼容 `keep-alive`）。
- 入口：菜单动态生成；快捷入口插入「业务待办」→ `/biz/todo/myTodo`；首页面板 P1 再做。

---

## 9. 菜单、权限、字典、快捷入口

### 9.1 菜单与按钮

| menu_id | 名称 | 父级 | 类型 | 路径/组件 | perms |
|---------|------|------|------|-----------|-------|
| 2102000000000000001 | 业务待办 | 0（order 48） | M | `todo` | — |
| 2102000000000000011 | 我的待办 | ...001 | C | `myTodo` / `biz/todo/myTodo/index` | —（仅登录） |
| 2102000000000000012 | 待办管理 | ...001 | C | `todoManage` / `biz/todo/todoManage/index` | `biz:todo:list` |
| 2102000000000000021 | 待办查询 | ...012 | F | `#` | `biz:todo:query` |
| 2102000000000000022 | 待办新增 | ...012 | F | `#` | `biz:todo:add` |
| 2102000000000000023 | 待办修改 | ...012 | F | `#` | `biz:todo:edit` |
| 2102000000000000024 | 待办删除 | ...012 | F | `#` | `biz:todo:remove` |
| 2102000000000000025 | 待办取消 | ...012 | F | `#` | `biz:todo:cancel` |
| 2102000000000000026 | 待办导出 | ...012 | F | `#` | `biz:todo:export` |

> 相比 v1 去掉了「转派」「催办」两个按钮权限。

### 9.2 角色授权

增量脚本显式补：

- 角色 2「管理员」：全部新菜单；
- 除散户（`role_key='app_user'`）外的现有角色：仅「我的待办」菜单。

### 9.3 字典

| dict_type | 名称 | 值 |
|-----------|------|----|
| `biz_todo_status` | 业务待办状态 | 0待处理 / 1已完成 / 2已取消 |
| `biz_todo_priority` | 优先级 | 0低 / 1中 / 2高 / 3紧急 |
| `biz_todo_type` | 类型 | task=普通待办（保留扩展） |
| `biz_todo_way` | 完成方式 | 1本人完成 / 2业务同步关闭 |
| `biz_todo_action` | 动作 | create/complete/sync/cancel/update |

ID：`dict_id` 30~34（当前最大 29），`dict_code` 90 起（当前最大 89）。

### 9.4 快捷入口

`entry_id=10`，「业务待办」，`path=/biz/todo/myTodo`，`link_type=0`，`perms=null`，`is_default=Y`，`order_num=5`。

---

## 10. 数据库增量脚本

新增 `script/sql/20261204_biz_todo.sql`（文件头写日期时间）：

1. `CREATE TABLE biz_todo` / `biz_todo_log`；
2. 字典 `sys_dict_type` / `sys_dict_data`；
3. 菜单 `sys_menu` + `insert ignore sys_role_menu`；
4. `sys_quick_entry`；
5. 可选的存量库自检 SQL（以注释给出）。

约束：不改 `ry_vue_5.X.sql` 基线；`INSERT` 带显式列名；可重复执行部分用 `insert ignore` / `where not exists`。

---

## 11. 实施计划

| 阶段 | 内容 | 产出 | 预估 |
|------|------|------|------|
| M1 后端骨架 | 增量 SQL、实体/枚举/Mapper/XML、BO/VO、我的分页与统计、详情 | 编译通过、接口可查 | 1 人日 |
| M2 后端动作 | 新增/批量、完成、取消、编辑、删除、通知、流转日志、`syncByBusiness`/`createByBusiness` | 主链路可跑通 | 1.5 人日 |
| M3 前端 | api/types、我的待办页、待办管理页、3 个弹窗/抽屉、快捷入口、深链 | 页面可点通 | 2 人日 |
| M4 联调验收 | 权限/并发/同步/通知降级/导出、前端构建 | 验收清单全过 | 0.5 人日 |

后续可加：自动超期提醒（SnailJob）、附件、首页面板、App 端、部门数据权限。

---

## 12. 验收标准

**功能**

1. 单发/批量指派：N 人收到 N 条待办与 N 条站内信，`batch_id` 一致；
2. 我的待办：只显示未完成项，统计准确，优先级/关键词/仅超期筛选正确，超期高亮；
3. 本人完成（可填说明）→ 行从我的待办消失 → 创建人收到完成回告；
4. 非本人无法完成（403 / 业务提示）；创建人只能取消，不能替处理人完成；
5. 取消后待办从我的待办消失，处理人收到取消通知；
6. 删除仅终态可用，未完成需先取消；
7. 详情流转记录顺序、操作人、说明正确；管理列表显示完成方式。

**业务同步**

1. 业务侧调用 `syncByBusiness` 后，关联未完成待办立即从「我的待办」消失，`complete_way='2'`；
2. 重复调用返回 0，不报错、不重复写日志；
3. 业务事务回滚时，待办关闭一并回滚（同事务）；
4. 无关联待办时调用不影响业务（返回 0）；
5. 业务撤销不会把已完成待办改回待处理。

**安全/并发**

1. 访问别人的待办详情 → 403；完成别人的待办 → 403；
2. 并发两次完成只生效一次，第二次提示状态已变更；
3. 无 `biz:todo:list` 访问管理接口 → 403；`app_user` 访问管理端 → 拒绝。

**通知/构建**

1. `mq.enabled=false` 时指派/完成通知仍落 `sys_message` 并收到 SSE，消息可跳到 `?todoId=` 自动打开详情；
2. `mvn -pl yuex-modules/yuex-biz -am -DskipTests compile` 通过；
3. `cd YueX-front/plus-ui && npm run build:prod` 通过。

---

## 13. 待确认与风险

| # | 事项 | 默认方案 |
|---|------|----------|
| 1 | 同步关闭后是否保留记录 | 默认保留（`status=1`，管理端可追溯）；要求彻底消失则改逻辑删除 |
| 2 | 业务侧"处理完成"具体在哪些方法里调 `syncByBusiness` | 接入第一个业务时确定；每个处理入口加一行 |
| 3 | 手工待办是否需要业务键 | 默认不需要；需要同步的待办由业务侧 `createByBusiness` 生成 |
| 4 | 取消权限是否下放 | 默认仅创建人/管理员；普通处理人不能取消 |
| 5 | 截止时间是否必填 | 选填 |
| 6 | 是否需要导出 | 默认保留（管理端） |

> 风险：`syncByBusiness` 依赖业务侧主动调用；漏调时待办会残留，兜底是本人完成/创建人取消。为了"不复杂"，v1 不引入定时对账；如果以后要求"漏调也能自动纠正"，再加按业务键批量查询的补偿任务。
