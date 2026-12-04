# YueX-api — 后端服务

基于 [RuoYi-Vue-Plus](https://gitee.com/dromara/RuoYi-Vue-Plus) 改造的全栈企业级后台管理系统的**后端**服务，采用前后端分离架构。

- **后端**: Spring Boot 3.5 + MyBatis Plus + Sa-Token + Redisson
- **许可证**: MIT
- **前端**: 见姊妹仓库 **YueX-front**（管理端 `plus-ui/`、用户端 `plus-ui-client/`）

---

## 目录

- [项目结构](#项目结构)
- [技术栈](#技术栈)
- [快速开始](#快速开始)
- [后端开发手册](#后端开发手册)
  - [模块地图](#模块地图)
  - [消息队列 (MQ)](#消息队列-mq)
  - [模块间数据访问规则](#模块间数据访问规则)
  - [用户端接口路径规则](#用户端接口路径规则)
  - [多端用户类型隔离](#多端用户类型隔离)
  - [AI 智能客服（yuex-ai）](#ai-智能客服yuex-ai)
  - [数据库表规范](#数据库表规范)
  - [注解速查表](#注解速查表)
  - [AOP 切面](#aop-切面)
  - [校验注解](#校验注解)
  - [工具类一览](#工具类一览)
  - [全局常量](#全局常量)
  - [异常体系](#异常体系)
  - [枚举类](#枚举类)
- [配置参考](#配置参考)
- [部署运维](#部署运维)
- [内置功能清单](#内置功能清单)
- [关键设计模式](#关键设计模式)
- [项目现状与优化建议](#项目现状与优化建议2026-12-04)

---

## 项目结构

```
YueX-api/
├── yuex-admin/                 # 🚀 后端启动模块 (Spring Boot 入口, 端口 8899)
│   └── src/main/java/cn/yuex/
│       └── web/controller/     # 认证等接口
│           ├── admin/          # 管理端 (AuthController, CaptchaController, IndexController)
│           └── client/         # 用户端 (AppAuthController)
│
├── yuex-common/                # 📦 公共模块 (24 个子模块)
│   ├── yuex-common-bom/        # 依赖版本管理 (BOM)
│   ├── yuex-common-core/       # 核心工具类、异常、常量、校验
│   ├── yuex-common-doc/        # SpringDoc API 文档 (Swagger)
│   ├── yuex-common-encrypt/    # 数据加密 (AES/RSA/SM2/SM4) + API 加解密
│   ├── yuex-common-excel/      # Excel 导入导出 (EasyExcel 扩展)
│   ├── yuex-common-idempotent/ # 防重复提交
│   ├── yuex-common-job/        # SnailJob 分布式任务客户端
│   ├── yuex-common-json/       # JSON 工具
│   ├── yuex-common-log/        # 操作日志记录
│   ├── yuex-common-mail/       # 邮件发送
│   ├── yuex-common-mq/         # RabbitMQ 消息队列
│   ├── yuex-common-mybatis/    # MyBatis Plus 扩展 (数据权限、自动填充等)
│   ├── yuex-common-oss/        # 对象存储 (S3/MinIO)
│   ├── yuex-common-ratelimiter/# 接口限流
│   ├── yuex-common-redis/      # Redis/Redisson 集成
│   ├── yuex-common-satoken/    # Sa-Token 认证鉴权
│   ├── yuex-common-security/   # 安全配置 (XSS、CORS、密码策略等)
│   ├── yuex-common-sensitive/  # 数据脱敏
│   ├── yuex-common-sms/        # 短信发送 (sms4j)
│   ├── yuex-common-social/     # 第三方登录 (JustAuth)
│   ├── yuex-common-sse/        # 服务端推送 (SSE)
│   ├── yuex-common-translation/# 数据翻译 (ID→名称等)
│   ├── yuex-common-web/        # Web 层通用配置
│   └── yuex-common-websocket/  # WebSocket 支持
│
├── yuex-modules/               # 🧩 业务模块
│   ├── yuex-system/            # 核心系统 (用户/角色/菜单/部门/字典/参数/通知/岗位)
│   ├── yuex-biz/               # 业务模块 (审批流)
│   ├── yuex-ai/                # AI 智能客服 (大模型对话 + 知识库检索)
│   ├── yuex-job/               # 定时任务管理
│   ├── yuex-generator/         # 代码生成器
│   └── yuex-demo/              # 功能演示示例
│
├── yuex-extend/                # 🔌 扩展服务
│   ├── yuex-monitor-admin/     # Spring Boot Admin 监控 (端口 8010)
│   └── yuex-snailjob-server/   # SnailJob 调度中心 (端口 8020/17999)
│
├── docs/                       # 📄 模块梳理 / 审计 / 接入记录（如流程模块）
│
└── script/                     # 🛠 运维脚本
    ├── bin/                    # 启停脚本 (ry.sh / ry.bat)
    ├── demo/                   # 演示数据 SQL（独立于主库，勿在生产执行）
    ├── docker/                 # Docker Compose 全套部署
    └── sql/                    # 主库安装 / 增量 SQL (MySQL)
```

---

## 技术栈

| 层级 | 技术 | 版本 |
|------|------|------|
| **后端框架** | Spring Boot | 3.5.15 |
| **ORM** | MyBatis Plus | 3.5.16 |
| **认证鉴权** | Sa-Token (JWT) | 1.45.0 |
| **缓存** | Redisson | 3.52.0 |
| **数据库** | MySQL 8.0 | — |
| **定时任务** | SnailJob | 1.10.0 |
| **API 文档** | SpringDoc OpenAPI | 2.8.17 |
| **工具库** | Hutool / Apache Commons | 5.8.43 |
| **对象映射** | MapStruct Plus | 1.5.0 |
| **Excel** | EasyExcel (Fastexcel) | 1.3.0 |
| **分布式锁** | Lock4j | 2.2.7 |

---

## 快速开始

### 环境要求

- **JDK** 17+
- **MySQL** 8.0+
- **Redis** 7.x
- **Maven** 3.6+

### 后端启动

```bash
# 1. 建库（脚本本身不含 CREATE DATABASE / USE，需先建库）
#    库名 yuex-vue 含中划线，SQL 中必须用反引号包裹
mysql -u root -p -e 'CREATE DATABASE IF NOT EXISTS `yuex-vue` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;'

# 2. 导入全量安装脚本（main 分支单文件全量，空库首次安装用）
#    ry_vue_5.X.sql = 应用库基线 V4（V3 + 20261203 增量折叠：34 张表结构；
#                     折叠内容：清理死按钮/「字典数据」隐藏路由、内置「管理员/散户」角色、
#                     业务类型字典数据清空、多级配置增加 config_key 列；
#                     种子数据只保留最基础系统数据 —— 根部门 100、admin 用户、
#                     超级管理员/管理员/散户角色、通用菜单/字典/参数/OSS/客户端/常用功能配置，
#                     不含业务数据与演示数据）
#    ry_job.sql     = SnailJob 调度中心 schema（23 张 sj_* 表，与业务表同库；
#                     仅导出 4 张配置表的数据，运行态/日志表只出结构）
mysql -u root -p yuex-vue < script/sql/ry_vue_5.X.sql
mysql -u root -p yuex-vue < script/sql/ry_job.sql

# 3. 主库增量脚本（按文件名字典序执行）
#    - 20261204_flow_audit_fix.sql：流程模块字段加宽 + 排序索引（存量库/空库都需执行）
#    - 20261204_ai_module.sql：AI 智能客服 5 张业务表 + 总开关 ai.enabled + 菜单权限（默认关闭，可重复执行）
#    后续新增变更仍按「YYYYMMDD_动作_对象.sql」追加
#    演示数据不在这里，按需另行执行 script/demo/ 下的脚本（勿在生产执行）
mysql -u root -p yuex-vue < script/sql/20261204_flow_audit_fix.sql
mysql -u root -p yuex-vue < script/sql/20261204_ai_module.sql

# 4. 修改 yuex-admin/src/main/resources/application-dev.yml 中的数据库和 Redis 连接

# 5. 启动
cd yuex-admin
mvn spring-boot:run
# 或使用 IDE 运行 YueXApplication.java
# 端口: 8899
```

> ⚠️ `ry_vue_5.X.sql` **不含 `DROP TABLE`**，仅适用于**空库首次安装**，不可在已有库上重复执行（会因主键冲突失败）。

---

# 后端开发手册

> **目标**: 让后续开发者快速找到已存在的轮子，避免重复造轮子。

## 模块地图

每个 `yuex-common-*` 模块解决一个横切关注点。开发新功能时，先去对应模块看是否已有能力可用：

| 需求 | 对应模块 | 关键类/注解 |
|------|----------|------------|
| 记录操作日志 | `yuex-common-log` | `@Log` → `LogAspect` |
| 接口限流 | `yuex-common-ratelimiter` | `@RateLimiter` → `RateLimiterAspect` |
| 防重复提交 | `yuex-common-idempotent` | `@RepeatSubmit` → `RepeatSubmitAspect` |
| 字段加密存储 | `yuex-common-encrypt` | `@EncryptField` → MyBatis 拦截器自动加解密 |
| API 传输加密 | `yuex-common-encrypt` | `@ApiEncrypt` → `CryptoFilter` |
| 数据脱敏 | `yuex-common-sensitive` | `@Sensitive` → Jackson 序列化时自动脱敏 |
| 字段翻译 | `yuex-common-translation` | `@Translation` → 序列化时自动翻译 |
| 数据权限 | `yuex-common-mybatis` | `@DataPermission` + `@DataColumn` → SQL 自动拼接 |
| Excel 导入导出 | `yuex-common-excel` | `@ExcelDictFormat` / `@ExcelEnumFormat` 等 |
| 对象映射 | `yuex-common-core` | `MapstructUtils` (基于 MapStruct Plus) |
| 邮件发送 | `yuex-common-mail` | `MailService` |
| 短信发送 | `yuex-common-sms` | sms4j 框架 |
| 对象存储 | `yuex-common-oss` | S3 兼容 (MinIO/阿里云/腾讯云等) |
| 第三方登录 | `yuex-common-social` | JustAuth (QQ/微信/微博/Gitee 等) |
| WebSocket 推送 | `yuex-common-websocket` | WebSocket 支持 |
| SSE 推送 | `yuex-common-sse` | 服务端事件推送 |
| 消息队列 | `yuex-common-mq` | `MqProducer` / `AbstractMqConsumer` / `IdempotentMessageHandler` |

---

## 消息队列 (MQ)

基于 `yuex-common-mq` 集成 RabbitMQ，默认关闭（`mq.enabled=false`），需在 `application-*.yml` 中开启并配置连接信息。业务队列/交换机命名统一以 `amqp-` 开头。

| 能力 | 关键类 | 说明 |
|------|--------|------|
| 发送消息 | `MqProducer` / `MqUtils` | 发送普通或延迟消息，自动生成 messageId |
| 消费消息 | `AbstractMqConsumer` | 子类继承后加 `@RabbitListener`，实现 `process()` |
| 幂等去重 | `IdempotentMessageHandler` | 基于 Redis SETNX + TTL，防止重复消费 |
| 失败重试 | 容器 `RetryTemplate` | 消费异常自动重试，次数由 `consumer.max-attempts` 控制 |
| 死信处理 | `setDefaultRequeueRejected(false)` + DLX | 重试耗尽拒绝且不重新入队，路由到死信队列 |

**使用示例**（参考 `cn.yuex.demo.mq` 包，演示接口见 `AmqpDemoController`）：

- **生产者**：注入 `AmqpDemoProducer`（或 `MqProducer`）发送，`MqUtils` 静态方法适用于非 Spring Bean 场景

```java
// 注入生产者发送普通消息
amqpDemoProducer.sendMessage(message);

// 注入生产者发送延迟消息（最终消费交换机为 amqp-demo-exchange）
amqpDemoProducer.sendDelayedMessage(message, 30000);

// 静态方式（非 Spring Bean 环境）
MqUtils.send(AmqpMqConstants.AMQP_DEMO_EXCHANGE, AmqpMqConstants.AMQP_DEMO_ROUTING_KEY, message);
```

- **消费者**：继承 `AbstractMqConsumer` 并加 `@RabbitListener`，实现 `process()`，见 `AmqpDemoConsumer`

**死信队列与重试机制**：

1. 消费异常时，`AbstractMqConsumer` 抛出异常 → 容器 `RetryTemplate` 按 `consumer.max-attempts`（默认 3 次）自动重试，重试间隔按 `initial-interval`/`multiplier`/`max-interval` 指数退避；
2. 重试耗尽后仍失败，容器拒绝消息且不重新入队（`setDefaultRequeueRejected(false)`）；
3. 队列声明了 `x-dead-letter-exchange`（见 `AmqpMqConfig` 的 `amqp-demo-queue`），失败消息被路由到 `amqp-demo-dlx-exchange` → `amqp-demo-dlx-queue`，由 `AmqpDemoDlxConsumer` 接收并记录/告警。

> 延迟消息依赖 `delay.<exchange>` 交换机与 TTL 死信队列的声明，见 `AmqpMqConfig`。

### 业务落地：消息通知（站内信 + SSE）

`cn.yuex.biz.mq` 是基于上述机制的第一个业务落地示例，业务代码发站内信统一走它：

| 类 | 说明 |
|----|------|
| `BizMessageProducer` | 生产者，注入后调用 `send(SysMessage)` / `send(SysMessage, Collection<Long>)` 多接收人 / `sendDelayed(SysMessage, delayMs)` |
| `BizMessageConsumer` | 消费者，经 `ISysMessageService` 落库 `sys_message` 后推送 SSE，推送内容取 `content`；推送走 `SseMessageUtils.publishMessage()`（Redis 发布订阅），多实例部署时各实例各自投递本机连接 |
| `BizMessageDlxConsumer` | 死信消费者，记录重试耗尽的消息通知，供人工补发 |
| `BizMessageMqConfig` | 队列/交换机/延迟/死信声明，队列前缀 `amqp-biz-message-*` |
| `FlowNotifyListener` | **流程站内信**：监听 `FlowTaskCreatedEvent`（有新待办）/ `FlowStatusEvent`（通过、驳回时回告发起人），在事务提交后交给 Spring 应用线程池发送；MQ 开启时走 `BizMessageProducer`，MQ 关闭或发送失败时降级为直接 `ISysMessageService.insertByBo` 落库 + SSE（见下方「为什么发通知要再异步一跳」） |

> **为什么发通知要再异步一跳**：引擎方法上的 `@Lock4j` order 是 `Ordered.HIGHEST_PRECEDENCE`，事务 advisor 是默认的 `LOWEST_PRECEDENCE`，order 越小越靠外 ⇒ **锁在外、事务在内**，`@TransactionalEventListener(AFTER_COMMIT)` 回调执行时锁**尚未释放**（`LockInterceptor` 的 release 在 `finally`）。若在回调里直接发 MQ，broker 不可达时的连接阻塞会全部落在锁内，同一 `instanceId` 的并发审批 3 秒后拿到 `LockFailureException` → 503。监听器因此只做一次入队（微秒级），真正的发送与阻塞交给 Spring 的应用线程池。
>
> 连带约束：异步线程没有 Sa-Token 请求上下文，**操作人ID 必须由事件携带**（`FlowTaskCreatedEvent#operatorId` / `FlowStatusEvent#operatorId`），不要在监听器里读 `LoginHelper` —— 它会静默返回 null 且不留日志。
>
> **发通知用的是 Spring 自带的应用线程池**（`applicationTaskExecutor`），不另外建池。`application.yml` 里的 `spring.task.execution.mode: force` 正是让该 Bean 必定存在的开关 —— `TaskExecutionAutoConfiguration` 的放行条件是「容器内没有 `Executor`」**或** `mode=force`，而本项目已有 `scheduledExecutorService` 这个 `Executor`，不配 `force` 就根本不会创建。该池默认 core=8、队列无界、空闲自动缩线程，无界队列意味着 `execute()` 既不阻塞也不回退到调用线程。
>
> 注意 `@Async`（操作日志、登录日志入库）走的也是这个池：Spring Boot 会自动注册一个 `AsyncConfigurer`，其 `getAsyncExecutor()` 即 `getBean("applicationTaskExecutor")`。注入时**类型必须写 `TaskExecutor`**，写 `Executor` / `ExecutorService` 都会因为 `scheduledExecutorService` 同时命中而出现两个候选。

```java
// 单接收人
SysMessage message = new SysMessage();
message.setReceiveUserId(userId);
message.setTitle("承包商资质到期提醒");
message.setContent("您管理的承包商「XX建筑有限公司」资质将于 2026-09-30 到期，请及时处理续期。");
message.setBusinessType("1");
message.setPcUrl("/contractor/detail");
bizMessageProducer.send(message);

// 多接收人（同一份通知发给多个审批人，按人展开为独立 MQ 消息）
bizMessageProducer.send(message, List.of(userId1, userId2));
```

> ⚠️ `BizMessageProducer` / `BizMessageConsumer` / `BizMessageMqConfig` 均带 `@ConditionalOnProperty(mq.enabled=true)`，MQ 关闭时**整体不装配**，消息不会被发送。业务代码按需注入，勿声明为必需依赖。
>
> ⚠️ **流程站内信不再依赖 MQ**：`dev` 的 `mq.enabled=true`，`prod` 为 `false`。MQ 关闭**或发送失败**时 `FlowNotifyListener` 会降级为**直接落库 `sys_message` + SSE 推送**，待办提醒与审批结果回告仍然生效（不再静默归零）；MQ 正常时仍走异步 + 重试 + 死信队列。

---

## 模块间数据访问规则

> **硬性规则**: 业务模块之间不允许直接注入对方 Mapper 或写 SQL JOIN 联表查询。

| 规则 | 说明 |
|------|------|
| 禁止跨模块注入 Mapper / 业务查询联表 | 业务模块不能直接注入其他模块的 Mapper；业务查询不允许联表关联 `system` 模块的表（尤其 `sys_user` 用户表、`sys_dept` 部门表）；**统计分析场景可以联表** |
| 可以调用 service 接口 | 跨模块取数可调用对方模块的 service 接口，但不得绕过 service 直接注入其 Mapper |
| 优先通用能力接口 | 用户/部门/角色/字典/参数/OSS 等通用能力优先用 `cn.yuex.common.core.service.*`（如 `UserService`、`DeptService`、`RoleService`）；该包内没有的能力直接调对方 service 接口即可，无需新建通用接口 |

> 示例：其他模块查用户昵称应调用 `UserService.selectUserNicksByIds()`，不能 `SysUserMapper.selectList()` 或 `LEFT JOIN sys_user`。
>
> 同理，跨模块写站内信应调用 `ISysMessageService.insertByBo()`，不能注入 `SysMessageMapper`。

---

## 用户端接口路径规则

> **核心原则**: 用户端（client）接口路径 = 管理端（admin）接口路径 + `/client` 前缀。

### Controller 分层

管理端与用户端的 Controller 通过包路径和类名前缀区分：

| 端 | 包路径 | 类名规则 | 示例 |
|------|--------|---------|------|
| 管理端 | `cn.yuex.system.controller.admin`（`system`/`monitor` 子包） | `SysXxxController` | `SysUserController` → `/system/user/**` |
| 用户端 | `cn.yuex.system.controller.client` | `AppXxxController` | `AppSysUserController` → `/client/system/user/**` |
| 管理端认证 | `cn.yuex.web.controller.admin` | `AuthController` 等 | `/auth/**` |
| 用户端认证 | `cn.yuex.web.controller.client` | `AppXxxController` | `AppAuthController` → `/client/auth/**` |

### 路径映射示例

| 管理端接口 | 用户端接口 |
|-----------|-----------|
| `GET /system/user/getInfo` | `GET /client/system/user/getInfo` |
| `GET /system/user/profile` | `GET /client/system/user/profile`（个人中心查询） |
| `PUT /system/user/profile` | `PUT /client/system/user/profile`（修改个人信息） |
| `PUT /system/user/profile/updatePwd` | `PUT /client/system/user/profile/updatePwd`（修改密码） |
| `POST /system/user/profile/avatar` | `POST /client/system/user/profile/avatar`（头像上传） |
| `POST /auth/login` | `POST /client/auth/login` |
| `POST /auth/register` | `POST /client/auth/register` |

### 规则说明

- 新增用户端接口时，先在对应管理端 Controller 中找到功能，路径前加 `/client` 前缀
- 用户端 Controller 类名统一以 `App` 开头，放入 `client` 包，与 `admin` 包内同名 `SysXxxController` 区分
- 匿名接口（登录前可调用）需在 `security.excludes` 放行，如移动端版本检查 `GET /client/system/appVersion?platform=xxx&versionCode=xxx`（读系统参数 `app.version`，按平台 JSON 策略判断是否强制更新；参数缺失或解析失败时一律放行，避免一次配置故障锁死 App）

---

## 多端用户类型隔离

> **核心原则**: 同一 `sys_user` 表存储多类用户，通过 `userType` 字段（`UserType` 枚举）区分 —— `sys_user`（本企业用户）、`app_user`（散户）。

### 登录 / 注册 / 访问规则

| 场景 | 规则 | 实现位置 |
|------|------|---------|
| 管理端登录 `/auth/login` | 仅 `sys_user`，`app_user` 拒绝 | `cn.yuex.web.controller.admin.AuthController` |
| 用户端登录 `/client/auth/login` | `app_user` 与 `sys_user` 均可 | `cn.yuex.web.controller.client.AppAuthController` |
| 用户端注册 `/client/auth/register` | 强制 `userType = app_user`（管理端无注册入口），注册成功后默认授予「散户」角色（`role_key = app_user`） | `AppAuthController` / `SysUserServiceImpl#registerUser` |
| 访问管理端接口 `/system/**` 等 | `app_user` 一律拒绝（无论是否被分配权限） | `SecurityConfig` 拦截器 |
| 访问用户端接口 `/client/**` | `sys_user` / `app_user` 均可 | `/client/**` 已加入 `security.excludes` |

> **内置角色**（初始化脚本 `ry_vue_5.X.sql` 种子）：`superadmin`（超级管理员，`user_id=1` 特权 + 角色判定）、`admin`（管理员，拥有全部菜单权限）、`app_user`（散户，注册自动授予、不分配菜单）。

### 核心实现：app_user 无法访问管理端接口

`SecurityConfig` 拦截器的 `check()` 中，在 `StpUtil.checkLogin()` 之后增加用户类型判断：

```java
// app_user 不允许访问管理端接口（/client/** 已被排除，此处拦截的均为管理端接口）
if (UserType.APP_USER.equals(LoginHelper.getUserType())) {
    throw new ServiceException("app_user 用户不允许访问管理端接口");
}
```

**关键设计**：由于 `/client/**` 已加入 `security.excludes`（拦截器排除），进入 `check()` 的请求均为管理端接口，因此该判断精准拦截 `app_user` 访问管理端，同时**不影响用户端未来鉴权需求**（`SaPermissionImpl` 保持不动，`app_user` 仍可被分配权限供用户端接口使用）。

---

## AI 智能客服（yuex-ai）

> 接入 OpenAI 兼容协议的大模型对话 + 本地知识库检索，先支撑「系统使用答疑」，后期在此之上扩展智能客服。
> 完整设计、RAG 打分公式、安全说明与扩展方向见 [`docs/ai-module-2026-12-04.md`](docs/ai-module-2026-12-04.md)。

| 能力 | 说明 |
|------|------|
| 多轮对话 | 会话与消息落库，默认带最近 10 轮历史；会话按 `user_id` 隔离，越权读/删一律拒绝 |
| 流式输出 | SSE：`conversation` → `reference`（可选）→ `delta`×N → `done`，失败推 `error`；客户端断开时把已生成部分内容以 `status=1` 落库 |
| 知识库检索 | 知识文档保存时自动切片（≤400 字/块），提问时按 IDF 加权关键词召回，命中切片拼进系统提示词并随回答返回引用 |
| 配置管理 | 地址、密钥、模型、提示词、采样/召回参数存 `biz_ai_config`（一场景一行，管理端「AI 配置」维护）；功能总开关 `ai.enabled` 在参数设置 |
| 换厂商不改代码 | DeepSeek / 通义千问兼容模式 / 硅基流动 / Ollama / OpenAI 均走 `POST {base_url}/v1/chat/completions`，只改「AI 配置」 |
| 双端接口 | 管理端 `/ai/**`；用户端 `/client/ai/**`（`@SaCheckLogin`，散户与企业用户都可用） |

**启用步骤**：执行 `script/sql/20261204_ai_module.sql`（建 5 张表 + 一条默认配置）→ 进「AI 配置」填 `api_key`（按需改模型/提示词/召回参数）→ 参数设置里把 `ai.enabled` 改成 `true` →（可选）录入知识库或执行 `script/demo/20261204_ai_knowledge_demo.sql`。

**配置**：模型参数全部在 `biz_ai_config`（`config_name`/`scene`/`base_url`/`api_key`/`model`/`system_prompt`/`temperature`/`max_tokens`/`history_rounds`/`request_timeout`/`rag_enabled`/`rag_top_k`/`rag_min_score`/`is_default`/`status`），按场景各配一套，请求 `scene` 未命中时回落到 `is_default=Y` 的配置；`sys_config` 只保留总开关 `ai.enabled`。改完即时生效，无需重启。

**接口**：

| 方法 | 路径（管理端 / 用户端同构） | 说明 |
|------|------------------------------|------|
| POST | `/ai/chat` | 非流式问答 |
| POST | `/ai/chat/stream` | 流式问答（`text/event-stream`） |
| GET | `/ai/status` | 功能状态（开关、密钥是否已配置、模型、召回开关） |
| GET | `/ai/conversation/list` | 我的会话列表 |
| GET | `/ai/conversation/{id}/messages` | 会话消息（正序，最多 200 条） |
| DELETE | `/ai/conversation/{ids}` | 删除我的会话（逻辑删除，含消息） |
| GET/POST/PUT/DELETE | `/ai/config/**` | AI 配置维护（权限点 `ai:config:*`，一场景一行） |
| GET/POST/PUT/DELETE | `/ai/knowledge/**` | 知识库维护（权限点 `ai:knowledge:*`），`POST /ai/knowledge/rebuildChunks` 重建切片 |

**权限点**：`ai:config:list/query/add/edit/remove`、`ai:knowledge:list/query/add/edit/remove`，需在菜单管理里配置后才会授予非超管角色；对话接口不占权限点（登录即可用，数据按用户隔离）。

**前端页面**（姊妹仓库 `YueX-front`）：

- 管理端 `plus-ui`：`src/views/ai/chat/index.vue`（智能对话，流式接收）、`src/views/ai/config/index.vue`（AI 配置）、`src/views/ai/knowledge/index.vue`（知识库），API 在 `src/api/ai/`；
- 用户端 `plus-ui-client`：`src/views/ai/chat/index.vue`（移动端适配的智能助手，路由 `/ai/chat`，顶部导航「智能助手」+ 首页快捷卡片进入），API 在 `src/api/ai/chat/`，请求默认带 `scene=customer_service`（未配置该场景时后端回落默认配置）。

管理端菜单由增量脚本第 9 段插入（AI 助手目录 + 3 个页面 + 8 个按钮，并授予「管理员」角色），**执行 SQL 后重新登录或刷新页面**即可看到；用户端是静态路由，无需配菜单。

> ⚠️ `api_key` 明文存 `biz_ai_config`，生产只给必要管理员授予「AI 配置」菜单权限；对外客服场景需先确认模型厂商的数据合规，并在提示词中要求用户不要粘贴密码、证件号。

---

## 数据库表规范

> **业务表命名规范**: 业务模块（非 `yuex-system`）新增数据库表，表名**必须以 `biz_` 开头**（如 `biz_contractor`、`biz_contractor_user`），与系统核心表 `sys_*` 区分；实体类、Mapper、Service 等 Java 类命名不受此限制。

### yuex-system 管理的数据库表 (23 张)

| 表名 | 实体类 | 说明 |
|------|--------|------|
| `sys_user` | `SysUser` | 用户表 |
| `sys_role` | `SysRole` | 角色表 |
| `sys_dept` | `SysDept` | 部门表（**业务表单「选完单位带出负责人」一律走公共接口** `GET /system/dept/leader/{deptId}`（`@SaCheckLogin`，只要登录，不占 `system:dept:list` —— 只被授予业务权限的角色也要用得起，同 `/listIgnoreDataScope` 与多级配置的 `/system/configTree/tree`，**各业务模块不要再自己开一个**；回 `DeptLeaderVo`（`userId` + `nickName`），昵称由 `@Translation(USER_ID_TO_NICKNAME)` 在序列化时翻译，免得前端为显示一个名字再调用户接口 —— 那条路要 `system:user:list`；部门不存在或没配 `sys_dept.leader` 时两个字段都是 null，Service 侧自行判空 —— `selectDeptLeaderById` 直接取 `getLeader()`，部门不存在会 NPE，故另走 `selectDeptLeaderVo`；前端封装在 `api/system/dept` 的 `deptLeader(deptId)`） |
| `sys_menu` | `SysMenu` | 菜单表 |
| `sys_post` | `SysPost` | 岗位表 |
| `sys_dict_data` | `SysDictData` | 字典数据表 |
| `sys_dict_type` | `SysDictType` | 字典类型表 |
| `sys_config` | `SysConfig` | 系统参数表（扁平的 `config_key` → `config_value`，走 `CacheNames.CONFIG` 缓存 + `getConfigKey`） |
| `sys_config_tree` | `SysConfigTree` | 多级配置表（配置树：`parent_id` 自关联 + `ancestors` 祖级列表；`config_type` 为配置域，同一张表按 `config_type` 存多套互不相干的树，查询必须带 `config_type` 条件；`config_key` 为配置键（可为空、全局唯一，业务按 key 引用节点，翻译走 `CONFIG_TREE_KEY_TO_NAME`）；与 `sys_config` 无任何关系，不复用其缓存；`queryById` / `queryByConfigKey` 带缓存 `CacheNames.SYS_CONFIG_TREE`，增/改/删一律清空该缓存组，页面另有「刷新缓存」按钮；**业务按配置域取树一律走公共接口** `GET /system/configTree/tree?configType=xxx`（`@SaCheckLogin`，只要登录，不占 `system:configTree:list` —— 同字典的 `/system/dict/data/type/{dictType}`；传 configType 返回该配置域整棵树、传 id 返回子树、都不传返回所有域的树，节点键为 id/label/parentId/weight/children，**`config_key` 非空时另带 `configKey`**、**`config_value` 非空时另带 `configValue`**（如奖励原因节点上的配置值 `10-200`；用 hutool `Tree#putExtra` 写，故是节点顶层键而不是嵌套的 `extra`），其中 **label 不是节点本名，而是「顶级 → 本级」的全路径名**（`企业/日常排查`，同 `CONFIG_TREE_KEY_TO_NAME` 翻译；同一层级下重名的节点在不同分支里很常见，本名区分不开，下拉与列表都要全路径），前端封装在 `api/system/configTree` 的 `configTreeByType(configType)`，**不要各业务模块再单开一个取树接口**（隐患来源曾这么干过）；**业务按节点筛选要展开下级时**（选中父节点连它的下级一起命中）同样不要自己查这张表或注入其 Mapper，走通用能力接口 `ConfigTreeService#selectConfigTreeIdsWithDescendants`（`ancestors` 判祖孙、含自身，节点不存在回空列表）） |
| `sys_oper_log` | `SysOperLog` | 操作日志表 |
| `sys_logininfor` | `SysLogininfor` | 登录日志表 |
| `sys_notice` | `SysNotice` | 通知公告表 |
| `sys_message` | `SysMessage` | 消息表（站内信，业务/流程消息通知） |
| `sys_oss` | `SysOss` | 文件管理表 |
| `sys_oss_config` | `SysOssConfig` | 文件配置表 |
| `sys_client` | `SysClient` | 客户端管理表 |
| `sys_social` | `SysSocial` | 第三方登录表 |
| `sys_user_role` | `SysUserRole` | 用户-角色关联表 |
| `sys_role_menu` | `SysRoleMenu` | 角色-菜单关联表 |
| `sys_role_dept` | `SysRoleDept` | 角色-部门关联表 |
| `sys_user_post` | `SysUserPost` | 用户-岗位关联表 |
| `sys_quick_entry` | `SysQuickEntry` | 常用功能条目表（首页快捷入口目录，图标存 `sys_oss.oss_id`；`path` 是 PC 端跳转地址，`app_path` 是移动端路由（选填，两端路径格式不同故分开存）） |
| `sys_user_quick_entry` | `SysUserQuickEntry` | 用户常用功能个性化表（记录的显隐与排序覆盖，无覆盖行时回落 `is_default`） |

### yuex-biz 管理的数据库表 (7 张)

| 表名 | 实体类 | 说明 |
|------|--------|------|
| `biz_flow_definition` | `BizFlowDefinition` | 流程定义表 |
| `biz_flow_node` | `BizFlowNode` | 流程节点表（`pick_assignee` = 1 表示该节点「由上一审批人指定审批人」，此时 `approver_type` + `approver_config` 只是**候选范围**：上一节点审批通过时经 `POST /flow/approve` 的 `nextApproverIds` 指定实际审批人，服务端校验其落在候选池内（单选节点只能选一人）后写入流程变量 `pickApprover_<nodeId>`；`resolveApprovers` 对该节点只读这个变量。`pickApprover_` 是引擎保留前缀，客户端传入的 variables 里带该前缀的键在发起 / 重新提交 / 审批时一律被剥掉，防止伪造；首个审批节点不能配置该开关（无上一审批人，保存时即拒绝）；待指定时下一节点不建待办，驳回目标也会排除尚未指定过的 pick 节点。审批弹窗通过 `GET /flow/nextApprovers/{taskId}` 取候选池，无需指定时返回 null） |
| `biz_flow_instance` | `BizFlowInstance` | 流程实例表 |
| `biz_flow_task` | `BizFlowTask` | 流程任务表 |
| `biz_flow_task_ext` | `BizFlowTaskExt` | 审批任务拓展表 |
| `biz_flow_history` | `BizFlowHistory` | 流程历史表 |
| `biz_flow_item_decision` | `BizFlowItemDecision` | 流程条目判定表（一行 = 某任务对某业务条目的一次同意 / 驳回；只增不改、无 `del_flag`，`uk_task_item` 保证同任务同条目只判一次；由 `IBizFlowItemDecisionService` 记录，业务 `FlowApproveValidator` 在「同意」前校验本节点是否还有条目未判定） |

#### 流程引擎行为约定（2026-12-04 审计修复后）

| 约定 | 说明 |
|------|------|
| 实例与任务一致性 | `approve` / `reject` / `transfer` 一律以**任务所属实例**为准，并校验请求中的 `instanceId` 与任务一致；实例非「进行中」时拒绝任何任务动作（避免撤销/驳回后残留待办把流程重新推起来） |
| 同一节点只允许一次处理 | `single` 与 `any`：一人通过后同节点其余待办置「已跳过」；`all`（会签）：其余待办保留，必须全部通过。只有 `any` 的 `candidate_ids` 会写候选人池，`single` / `all` 只认 `assignee_id` 本人，禁止代签 |
| 审批人有效性 | 按角色/表达式解析出的审批人统一过滤：账号存在、状态正常、非散户；解析为空时建链直接报错，不会生成 `assignee_id` 为空的死待办 |
| 链路空保护 | 发起 / 重新提交 / 重新审批时若按条件算不出任何可激活节点，直接抛业务异常并回滚，不再产生「进行中但 0 待办」的僵尸实例 |
| 重走权限 | HTTP 调用 `resubmit` / `reApprove` 仅允许当前发起人，或持有 `flow:flowInstance:edit` 的管理员（管理员代重走时发起人保持不变）；服务端内部显式传 `initiatorId` 时不受限（业务自动重走/定时任务）。重走会清空上一轮的 `pickApprover_*` 变量并刷新 `start_time` |
| 只读接口鉴权 | `chain` / `taskExt` 增加对象级鉴权：发起人、链路参与人（任务处理人/候选人/历史操作人）或持有 `flow:flowInstance:query` / `flow:flowInstance:list` 的管理员；`rejectTargets` 仅当前待办处理人可查 |
| 管理端实例只读 | `flowInstance` 只保留 list / get / export，增改删接口已下线（实例只能由引擎驱动，避免绕过状态机与软删占用 `uk_business` 导致业务永久无法再发起） |
| 节点活配置保护 | 定义存在进行中实例时，`flowNode.edit` 只允许改名称/备注；审批人/排序/条件等配置必须走「新增版本」 |
| 重新审批入口 | 新增 `POST /flow/reApprove`，语义为「已通过的流程在业务数据变更后重走一轮」，前端可用 |
| 撤销锁键 | 撤销统一按 `instanceId` 加锁（按业务撤销的接口先查实例再按实例撤销），与审批动作同一把锁，避免并发丢失更新 |
| 增量脚本 | 索引与字段加宽见 `script/sql/20261204_flow_audit_fix.sql`；唯一约束需先查重再手工加（脚本末尾附检查 SQL） |

### yuex-ai 管理的数据库表 (5 张)

| 表名 | 实体类 | 说明 |
|------|--------|------|
| `biz_ai_config` | `AiConfig` | AI 配置表（一场景一行：`base_url`/`api_key`/`model`/`system_prompt`/采样与召回参数；`is_default=Y` 是场景未命中时的回落配置；逻辑删除，场景唯一靠应用层校验） |
| `biz_ai_conversation` | `AiConversation` | AI 会话表（按 `user_id` 隔离；`scene` 决定用哪套配置；`message_count` / `last_message_time` 供列表展示） |
| `biz_ai_message` | `AiMessage` | AI 消息表（`role` = system/user/assistant；`status=1` 表示模型报错或客户端断开，`error_msg` 记原因；`ref_json` 存知识库引用——列名避开 MySQL 保留字 `references`；token 与耗时用于成本排查） |
| `biz_ai_knowledge` | `AiKnowledge` | 知识库文档表（管理员录入原文，保存时自动切片并回写 `chunk_count`；停用后不参与召回） |
| `biz_ai_knowledge_chunk` | `AiKnowledgeChunk` | 知识库切片表（**无逻辑删除**：保存时按 `knowledge_id` 物理删除重建，避免堆积；冗余 `title`/`keywords` 供召回打分免联表） |

> 建表、初始配置与总开关见 `script/sql/20261204_ai_module.sql`（旧版写在 `sys_config` 的 `ai.*` 参数会被自动迁移到默认配置行）；演示知识库见 `script/demo/20261204_ai_knowledge_demo.sql`（勿在生产执行）。详细设计见 `docs/ai-module-2026-12-04.md`。

---

## 注解速查表

> 项目中定义的所有自定义注解，了解它们可以大量减少手写样板代码。

### 1. `@Log` — 操作日志记录

```java
// 来自: yuex-common-log
@Log(title = "用户管理", businessType = BusinessType.INSERT, operatorType = OperatorType.MANAGE)
@PostMapping("/add")
public R<Void> add(@RequestBody SysUser user) { ... }
```

| 属性 | 类型 | 说明 |
|------|------|------|
| `title` | String | 模块名称 |
| `businessType` | BusinessType | 操作类型: INSERT/UPDATE/DELETE/GRANT/EXPORT/IMPORT/FORCE/GENCODE/CLEAN |
| `operatorType` | OperatorType | 操作人类别: MANAGE/MOBILE |
| `isSaveRequestData` | boolean | 是否保存请求参数 (默认 true) |
| `isSaveResponseData` | boolean | 是否保存响应数据 (默认 true) |
| `excludeParamNames` | String[] | 排除的参数名 (如 "password","salt") |

**处理链**: `LogAspect` (AOP) → 发布 `OperLogEvent` → `OperLogEventListener` 异步入库

---

### 2. `@RateLimiter` — 接口限流

```java
// 来自: yuex-common-ratelimiter
@RateLimiter(key = "#loginBody.username", time = 60, count = 5, limitType = LimitType.IP)
@PostMapping("/login")
public R<LoginUser> login(@RequestBody LoginBody loginBody) { ... }
```

| 属性 | 类型 | 说明 |
|------|------|------|
| `key` | String | 限流 key，支持 SpEL 表达式 (默认取方法全限定名) |
| `time` | int | 时间窗口 (秒)，默认 60 |
| `count` | int | 窗口内允许次数，默认 100 |
| `limitType` | LimitType | DEFAULT (全局限流) / IP (按 IP 限流) / CLUSTER (集群限流) |
| `message` | String | 限流提示信息 (支持 i18n key) |

**处理链**: `RateLimiterAspect` → Redisson RRateLimiter → `ServiceException` (超限时)

---

### 3. `@RepeatSubmit` — 防重复提交

```java
// 来自: yuex-common-idempotent
@RepeatSubmit(interval = 5000, message = "请勿重复提交")
@PostMapping("/save")
public R<Void> save(@RequestBody SysUser user) { ... }
```

| 属性 | 类型 | 说明 |
|------|------|------|
| `interval` | int | 间隔时间 (ms)，默认 5000 |
| `timeUnit` | TimeUnit | 时间单位，默认 MILLISECONDS |
| `message` | String | 提示信息 (支持 i18n) |

**原理**: 基于 `请求URI + md5(token + 请求参数)` 生成唯一 key，存入 Redis 并设置 TTL。在间隔时间内重复请求会被拦截。

**处理链**: `RepeatSubmitAspect` → Redis SETNX → 成功放行 / 失败抛 `ServiceException`

---

### 4. `@Sensitive` — 数据脱敏

```java
// 来自: yuex-common-sensitive
public class SysUser {
    @Sensitive(strategy = SensitiveStrategy.PHONE)
    private String phoneNumber;   // 序列化时自动脱敏: 138****1234

    @Sensitive(strategy = SensitiveStrategy.ID_CARD)
    private String idCard;        // 脱敏: 3301**********1234

    @Sensitive(strategy = SensitiveStrategy.PASSWORD)
    private String password;      // 脱敏: ******
}
```

| 属性 | 类型 | 说明 |
|------|------|------|
| `strategy` | SensitiveStrategy | 脱敏策略 (见下方枚举) |
| `roleKey` | String | 拥有此角色的用户可见原文 |
| `perms` | String | 拥有此权限的用户可见原文 |

**内置策略**:
`ID_CARD` | `PHONE` | `ADDRESS` | `EMAIL` | `BANK_CARD` | `CHINESE_NAME` |
`FIXED_PHONE` | `USER_ID` | `PASSWORD` | `IPV4` | `IPV6` |
`CAR_LICENSE` | `FIRST_MASK` | `STRING_MASK` | `MASK_HIGH_SECURITY` | `CLEAR` | `CLEAR_TO_NULL`

**处理链**: `SensitiveHandler` (Jackson 序列化器) → 自动应用于 JSON 响应

> **规范**: 查询接口返回体（VO）中的**手机号、身份证**字段必须使用 `@Sensitive` 脱敏（`SensitiveStrategy.PHONE` / `SensitiveStrategy.ID_CARD`）；仅用户查看本人信息（个人中心）时可豁免。入参（Bo/请求体）不加 `@Sensitive`，数据库仍存明文。

---

### 5. `@EncryptField` — 字段数据库加密存储

```java
// 来自: yuex-common-encrypt
public class SensitiveRecord {
    @EncryptField(algorithm = AlgorithmType.AES)
    private String secretData;          // 入库自动加密，出库自动解密

    @EncryptField(algorithm = AlgorithmType.SM4)
    private String nationalSecretData;  // 国密算法
}
```

| 属性 | 类型 | 说明 |
|------|------|------|
| `algorithm` | AlgorithmType | 算法: BASE64 / AES / RSA / SM2 / SM4 |
| `password` | String | 自定义密码 (可选) |
| `publicKey` | String | 公钥 (RSA/SM2 时使用) |
| `privateKey` | String | 私钥 |
| `encode` | EncodeType | 编码方式: BASE64 / HEX |

**处理链**:
- **写入**: `MybatisEncryptInterceptor` (拦截 ParameterHandler) → `EncryptorManager` 加密
- **读取**: `MybatisDecryptInterceptor` (拦截 ResultSetHandler) → `EncryptorManager` 解密

> 💡 **对开发者完全透明** — 只需在实体字段加注解，MyBatis 拦截器自动处理。

---

### 6. `@ApiEncrypt` — API 传输加密

```java
// 来自: yuex-common-encrypt
@ApiEncrypt(response = true)  // response=true 表示响应也加密
@PostMapping("/sensitive-api")
public R<String> handleSensitiveData(@RequestBody String encrypted) { ... }
```

**处理链**: `CryptoFilter` (Servlet Filter) → 检测请求头加密标记 → 解密请求体 / 加密响应体

**报文结构**: 请求体 / 响应体用随机 32 位 AES 密钥加密，AES 密钥再用非对称算法加密后放入 `encrypt-key` 头（响应方向同理，加密后的 AES 密钥放响应头）。

**算法与密钥**（`api-decrypt.algorithm`，默认 `RSA`；切换算法时前后端必须同步）：

| algorithm | 密钥编码 | `encrypt-key` 头里的密文 | 前端对应 env |
|-----------|----------|--------------------------|--------------|
| `RSA` | Base64（PKCS#8 私钥 / SPKI 公钥，不带 PEM 头） | Base64 | `VITE_APP_RSA_PUBLIC_KEY`（加密）/ `VITE_APP_RSA_PRIVATE_KEY`（解密） |
| `SM2` | Hex（私钥 64 位；公钥 `04` 开头 130 位） | Hex，C1C3C2 且带 `04` 前缀 | `VITE_APP_SM2_PUBLIC_KEY`（加密）/ `VITE_APP_SM2_PRIVATE_KEY`（解密） |

| 配置项 | 说明 |
|--------|------|
| `api-decrypt.enabled` | 总开关。`false` 时过滤器不注册，`@ApiEncrypt` 不生效（也不校验加密头），接口按明文处理 |
| `api-decrypt.algorithm` | `RSA` / `SM2`（`ApiEncryptAlgorithm`），只读对应算法的密钥字段 |
| `api-decrypt.publicKey` / `privateKey` | RSA：响应加密公钥 / 请求解密私钥 |
| `api-decrypt.sm2PublicKey` / `sm2PrivateKey` | SM2：响应加密公钥 / 请求解密私钥 |
| `api-decrypt.headerFlag` | 传输 AES 密钥的头名，默认 `encrypt-key` |

> - SM2 密文统一按 **Hex + `04` 前缀（C1C3C2）**，与 Hutool `SM2Engine` 默认输出一致；前端 `sm-crypto` 的 `doEncrypt` 不带 `04` 前缀，`plus-ui/src/utils/jsencrypt.ts` 已做补前缀 / 去前缀。
> - 生成 SM2 密钥对：`node -e "console.log(require('sm-crypto').sm2.generateKeyPairHex())"`（公钥 130 位含 `04`，私钥 64 位）；Hutool 可直接识别该 Hex 格式，无需转换。
> - 启动即校验：所选算法缺密钥时 `CryptoFilter` 创建即抛异常，不会等请求进来才暴露。
> - 开启后，带 `@ApiEncrypt` 的接口若请求不带加密头会直接 403——联调时先确认 `VITE_APP_ENCRYPT` 与 `api-decrypt.enabled` 成对开启。

---

### 7. `@Translation` — 数据翻译 (ID→名称)

```java
// 来自: yuex-common-translation
public class OperLogVO {
    @Translation(type = "USER_ID_TO_NAME", mapper = "operUserId")  // 翻译字段
    private Long operUserId;       // 原始值: 1
    private String operUserName;   // 翻译结果: "张三" (自动填入)
}
```

| 内置翻译类型 | 说明 |
|-------------|------|
| `USER_ID_TO_NAME` | 用户 ID → 用户名 |
| `USER_ID_TO_NICKNAME` | 用户 ID → 昵称 |
| `DEPT_ID_TO_NAME` | 部门 ID → 部门名称 |
| `DICT_TYPE_TO_LABEL` | 字典值 → 字典标签 |
| `OSS_ID_TO_URL` | OSS ID → 文件 URL |
| `CONFIG_TREE_KEY_TO_NAME` | 多级配置**配置键 → 配置全路径名**（`sys_config_tree.config_key`，见 `ConfigTreeService`；沿 `parent_id` 爬到顶层再拼回，顶级 → 本级用 `/` 分隔，如 `企业/日常排查` —— 与 `/system/configTree/tree` 的 label 同一口径，不同分支下的同名节点因此能区分；按 key 走 `CacheNames.SYS_CONFIG_TREE` 缓存，每级一次缓存读，增/改/删一律清空该缓存组） |

**扩展**: 实现 `TranslationInterface` 并加 `@TranslationType("YOUR_TYPE")` 即可注册新的翻译类型。

> ⚠️ 翻译实现类没有 `@Component`，靠 `yuex-common-translation` 的 `META-INF/spring/...AutoConfiguration.imports` 逐行注册 —— **新增实现类必须把全限定名加进该文件**，否则 `TranslationConfig` 拿不到这个 Bean，注解静默不翻译（不报错、值为 null）。
>
> 翻译实现依赖 `cn.yuex.common.core.service.*` 里的通用能力接口（common 模块不能反向依赖业务模块），所以给新实体加翻译要连做三件事：common-core 加能力接口 → 业务模块的 ServiceImpl 实现它 → translation 模块加实现类并注册。

---

### 8. `@DataPermission` + `@DataColumn` — 数据权限

```java
// 来自: yuex-common-mybatis
@DataPermission({
    @DataColumn(key = "deptName", value = "dept_id"),
    @DataColumn(key = "userName", value = "user_id")
})
@Select("SELECT * FROM sys_user WHERE 1=1")
List<SysUser> selectUserList();
```

框架会根据用户角色的数据权限范围，自动在 SQL 中追加 `AND dept_id IN (...)` 等过滤条件。

**处理链**: `DataPermissionPointcutAdvisor` (AOP 设置上下文) → `PlusDataPermissionInterceptor` (MyBatis 拦截器) → `PlusDataPermissionHandler` (SQL 改写)

---

### 9. Excel 相关注解

所有注解在 `yuex-common-excel` 模块中，与 EasyExcel 配合使用。

| 注解 | 作用 | 示例 |
|------|------|------|
| `@ExcelDictFormat` | 字典值格式化 (导出 "1"→"男")；`dropdown = false` 关掉该列自动生成的下拉与数据校验（逗号串的多选列必须关） | `@ExcelDictFormat(dictType = "sys_user_sex")` |
| `@ExcelEnumFormat` | 枚举值格式化 | `@ExcelEnumFormat(enumClass = StatusEnum.class)` |
| `@CellMerge` | 相同值单元格合并 | `@CellMerge(index = 1)` |
| `@ExcelDynamicOptions` | 动态下拉选项 | `@ExcelDynamicOptions(providerClass = DeptOptionsProvider.class)` |
| `@ExcelNotation` | 单元格批注 | `@ExcelNotation("请勿修改此列")` |
| `@ExcelRequired` | 必填标记 (红色表头) | `@ExcelRequired` |
| `@ExcelImage` | 图片列：导出为单元格内嵌图片、导入时从单元格 / 表头合并区取图（字段值仍是 OSS ID/URL）；`columns > 1` 时表头横向合并（多行表头下跨全部表头行）、多图横向排列，导入按整段列区间取图 | `@ExcelImage(columns = 3, columnWidth = 23, rowHeight = 80)` |

> **多行表头（`@ExcelProperty({"一级", "二级"})`）导出已支持**：层数不足的列由 fastexcel 自动纵向合并，同一个父表头横向合并。公共处理器已对齐 —— `ExcelDownHandler` 的下拉校验从表头之后的第一行开始（不再压在最后一行表头上）；`ExcelImageWriteHandler` 的图片列表头合并成「全部表头行 × N 列」的矩形块（会先删掉与该块相交的自动纵向合并区，否则 POI 报合并区重叠）。`@CellMerge` / `@ColumnWidth` 与表头行数无关。
>
> **字典列的提示与下拉是自动带的**：`ExcelUtil.exportExcel` 的每个重载都注册 `ExcelDownHandler`，扫到 `@ExcelDictFormat(dictType = …)` 就给该列加上「填写说明 / 填写内容只能为下拉中数据，其他数据将导致导入失败」的提示框、STOP 错误框和一个**单选**下拉（选项取字典标签，超过 20 项或 255 字符改用隐藏 sheet）。加提示不用写代码。**但库里存逗号串的多选列必须显式 `dropdown = false`** —— Excel 的序列校验只支持单选：点一下下拉会把整格替换成单个值、丢掉其它值，手打的 `日常排查,季节性排查` 又会被 STOP 拦下，提示与要求正好相反（`biz_check_list.check_category` 因此关掉了下拉，填写说明改由 `@ExcelNotation` 批注写）。
>
> 关掉下拉不影响**翻译**：导出照旧把 `0,3` 翻成标签、导入照旧把 `日常排查,季节性排查` 翻回值（`DictService#getDictValue` 按分隔符逐个翻，导入对象上不必自己 split）。但导入侧的**校验**没有免费午餐：认不得的标签会被静默翻成空串（`map.getOrDefault(l, "")`，存出 `0,,3` 也不报错），`@DictPattern` 也拦不住（它拿**整串**去翻译，只要有一个元素译得通就通过），要真校验只能在导入监听器里逐个比对。

**图片列（导入 / 导出双向）** — `@ExcelImage` 在两侧都只声明「这一列是图片」，导入导出都要配套实现，只加注解会静默退化成普通文本列（导出把 OSS ID 直接写出去、导入读不到值）。

导出：VO 字段标注解 + 导出时注册 `ExcelImageWriteHandler`：

```java
// VO：字段类型保持 String，值仍是 OSS ID（改成 byte[] 会让 @AutoMapper 生成不可映射的字段）
@ExcelImage
@ExcelProperty(value = "身份证人像面")
private String idCardFront;

// 多图列（如现场照片）：表头横向合并 3 列，图片从左到右排、排满换行。
// ⚠️ columns > 1 的字段必须是最后一个 @ExcelProperty 字段（构造处理器时校验，否则抛 ServiceException）
@ExcelImage(columns = 3)
@ExcelProperty(value = "现场照片")
private String scenePhoto;

// Controller：注册处理器 + 传入取值器（把字段值解析成图片字节）
ExcelImageWriteHandler handler = new ExcelImageWriteHandler(FooExportVo.class, ossImageResolver);
ExcelUtil.exportExcel(list, "承包商人员查询", FooExportVo.class, response, handler);
```

> 导出**空模板**时取值器传 `null`：没有数据行，处理器只负责表头横向合并与列宽（如现场照片表头要横跨 3 列，否则模板与导入规则对不上）。

导入：同一套注解标在导入对象上，监听器继承 `ExcelImageImportListener`（列名不必硬编码），只实现 `saveData` 落库：

```java
// VO：与导出一致的注解，字段接住的是存图器返回的 OSS ID
// @NotBlank 兜住「必须有图」：取不到图时字段是 null，正好在校验阶段被拦下
@ExcelImage
@ExcelProperty(value = "身份证人像面")
@NotBlank(message = "身份证人像面不能为空")
private String idCardFront;

// Listener：取图 / 存图 / 回填字段 / 校验都在基类里，子类只管业务落地
public class FooImportListener extends ExcelImageImportListener<FooImportVo> {
    public FooImportListener(byte[] bytes, ExcelImageUploader imageUploader) {
        // 三参构造器 = 默认开启 JSR-303 校验；关掉用四参传 Boolean.FALSE
        super(bytes, FooImportVo.class, imageUploader);
    }
    @Override
    protected void saveData(FooImportVo data, int rowIdx) { ... }
}

// 存图器：upload 是唯一必须实现的方法；rollback 默认空实现，不写就会给失败行留下孤儿图片
public class FooImageUploader implements ExcelImageUploader {
    @Override
    public String upload(String fieldName, byte[] bytes) { ... }
    @Override
    public void rollback(String fieldName, String value) { ... }  // 行失败时按 upload 的返回值删回去
}

// Controller：字节给监听器读图，另起一份流给 fastexcel 解析文本
// （POI 的 WorkbookFactory 会读尽并关闭入流，两份解析不能共用同一个流）
byte[] bytes = file.getBytes();
FooImportListener listener = new FooImportListener(bytes, ossImageUploader);
ExcelResult<FooImportVo> result = ExcelUtil.importExcel(new ByteArrayInputStream(bytes), FooImportVo.class, listener);
```

| 参与者 | 位置 | 说明 |
|--------|------|------|
| `@ExcelImage` | `cn.yuex.common.excel.annotation` | 标注图片列（导入导出通用）。`columnWidth`（字符数，默认 23）/ `rowHeight`（磅，默认 80）控制单张图占的单元格尺寸，仅导出侧生效；`columns`（横向跨度，默认 1）大于 1 时表头合并成一段（多行表头下跨全部表头行）、图片从左到右排满换行，导入按这段列区间取图 —— **跨多列的字段必须是最后一个 `@ExcelProperty` 字段**（构造处理器时直接抛 `ServiceException`） |
| `ExcelImageResolver` | `cn.yuex.common.excel.core` | 导出取值器：`byte[] resolve(String value)`，返回 null 则单元格留空；字段存多张图时覆写默认方法 `List<byte[]> resolveAll(String value)`，返回几张就按 `columns` 横向排几张（一行排满再换行，行高按行数放大）；excel 模块不依赖任何存储 |
| `ExcelImageWriteHandler` | `cn.yuex.common.excel.handler` | 导出处理器：`afterCellDataConverted` 注入图片（多张按 `relative` 列偏移横向排、`top/bottom` 磅偏移换行），`afterCellDispose` 合并表头（「全部表头行 × N 列」的矩形块，先删掉与它相交的自动纵向合并区）、设整段列宽与「行数 × 行高」行高（否则被 `LongestMatchColumnWidthStyleStrategy` 按表头文字压扁）；取值器传 null 时只做表头合并与列宽（导出空模板用） |
| `ExcelImageUploader` | `cn.yuex.common.excel.core` | 导入存图器：`String upload(String fieldName, byte[] bytes)`，一张图调一次，返回写回字段的值（典型为 OSS ID），返回 null 则这一张略过；可选钩子 `void rollback(String fieldName, String value)`（默认空实现）在行失败时逐张回滚本行已存的图片（一格多图时每张回调一次），实现方不必自己拆逗号 |
| `ExcelImageImportListener` | `cn.yuex.common.excel.core` | 导入监听器基类：按 `@ExcelImage` 认列（列名取 `@ExcelProperty`，没写则回落字段名），按**表头合并区**求列区间（没合并时按 `columns` 兜底），把该行这段列里的**全部图片**逐张存图、返回值以英文逗号拼接后回填；图片既认 POI drawing 的浮动图，也认 WPS `DISPIMG` 与 Excel 365 富值的「嵌入单元格」图片（`.xlsx` 包级解析）。默认在 `saveData` 之前按 Default 组跑 JSR-303 校验（四参构造器可关），失败行回调 `rollback` 清理；子类只实现 `saveData` |
| `ExcelEmbeddedImageReader` | `cn.yuex.common.excel.core` | 包内工具：从 `XSSFSheet` 读「嵌入单元格」图片 —— WPS 走 `xl/cellimages.xml`（单元格公式 `DISPIMG("ID_xxx",1)`）+ 其 rels，Excel 365 走 `xl/metadata.xml` → `xl/richData/*`（单元格 `vm` 属性）；两种格式并存时都解析，失败只 warn 不中断导入 |
| `OssImageResolver` | `cn.yuex.biz.oss` | OSS ID → 图片字节：`resolve` 取第一张、`resolveAll` 取逗号分隔的全部（导出走后者，按 `columns` 横向排列；单张读失败只跳过这一张，不中断导出），可直接复用 |
| `OssImageUploader` | `cn.yuex.biz.oss` | 图片字节 → OSS ID（导入用；上传失败直接抛异常计入该行失败，不静默丢图）；行失败时按 ossId 调 `ISysOssService#deleteWithValidByIds` 删掉刚上传的对象，可直接复用 |

> 仅支持 xlsx（POI 的 XSSF 模型，且 `CellExtraTypeEnum` 不含 PICTURE，图片只能由 POI 自己开工作簿读）。
> `@ExcelImage` 的导入字段**必须是 String**，否则监听器构造时即抛 `ServiceException`。
> 取不到图时字段保持 null、基类本身不报错 —— 要让「必须有图」成为硬性要求，给图片字段加 `@NotBlank` 即可（基类默认开启校验，失败行计入该行错误且**不会落库**）。
> **多图列（如现场照片）横向排布**：导出侧 `@ExcelImage(columns = 3)` 把表头合并成 3 列（多行表头下跨全部表头行），`resolveAll` 返回的图片从左到右排、排满换行、行高按行数放大；导入侧按**表头合并区**取该行整段列里的全部图片（不要求图片落在某一格），逐张 `upload`、英文逗号拼接后写回字段，失败行按张回滚。
> **「嵌入单元格」图片也认**：WPS 的 `DISPIMG`（`xl/cellimages.xml`）与 Excel 365 的「放置在单元格中」（`xl/richData/*` 富值）都支持，与普通浮在单元格上方的 drawing 图片混排时一起收集。导出仍写浮动图片 —— 写 `DISPIMG` 是 WPS 专有扩展、写 Excel 富值兼容性风险大，横向排布后观感与嵌入式一致。
> ⚠️ 只读**第一张 sheet**（`FastExcel.read(...).sheet()` 固定第一张），且只支持 `.xlsx`；图片区多列时后几列没有单元格数据，文本解析照旧只看「现场照片」那一格。
> ⚠️ 导入对象上的约束**不要标 `groups`**：基类是按空组（Default）校验的，把 Bo 上那套 `AddGroup / EditGroup` 照搬过来会让校验**静默失效**（不加 `@Validated` 也不报错的坑）。
> ⚠️ **存图发生在上传阶段、校验与落库都在其后**（图片列的 `@NotBlank` 要靠回填值才能校验），所以校验失败、落库报错的行会把已上传的图片留成**孤儿数据**。存图器实现 `rollback` 即可让基类在行失败时逐个字段回调清理；不实现则孤儿文件只能靠人工/定时任务回收。回滚自身的异常只记 warn —— 它发生在行已失败之后，抛出去会把用户看到的失败原因替换成存储层报错。
> ⚠️ 回滚只负责「本行刚存进去的图片」：若 `saveData` 分步写库、可能抛异常前已把图片 ID 落到业务表，需自行保证「要么整行成功、要么抛异常前不留引用」，否则回滚会删掉仍被引用的图片。
>
> ⚠️ **`@ColumnWidth` 默认是失效的**：`ExcelUtil.exportExcel` 总会注册 `LongestMatchColumnWidthStyleStrategy`，其按单元格内容的字节长度重算列宽，注解里的宽度会被覆盖（所有列都按内容自动算；空模板更明显 —— 没有数据行，列宽 = 表头文字长度，5 个字的表头就是 15 宽）。要固定列宽，字段上标 `@ColumnWidth(n)`（n 为字符数）**并**在 `exportExcel` 里注册 `ExcelColumnWidthWriteHandler`：

```java
// 字段/类上的 @ColumnWidth 由这个处理器晚一步重新写一遍，才盖得住按内容算出的宽度
ExcelUtil.exportExcel(list, "导入模板", FooImportVo.class, response,
    new ExcelColumnWidthWriteHandler());
```

| 类 | 位置 | 说明 |
|----|------|------|
| `ExcelColumnWidthWriteHandler` | `cn.yuex.common.excel.handler` | 固定列宽：把 `@ColumnWidth` 声明的列宽晚一步写回（`order = FILL_STYLE`）。**光「注册在内置处理器之后」不够** —— 实测按默认顺序注册，写出的文件里仍是按内容算的宽度，必须抬高 order 才生效；只在表头行与首个数据行上设置，未标注解的列不干预 |

> 表头**行高**不用处理器：类上标 `@HeadRowHeight(n)`（磅）原生生效（没有任何内置处理器去改行高）。`@ContentRowHeight(n)` 是数据行行高，同样原生生效。
> `ExcelImageWriteHandler`（图片列）自己设列宽行高，与上面这套无关。

---

## AOP 切面

| 切面 | 注解 | 位置 | 说明 |
|------|------|------|------|
| `LogAspect` | `@Log` | `yuex-common-log` | 环绕通知，记录操作日志 |
| `RateLimiterAspect` | `@RateLimiter` | `yuex-common-ratelimiter` | 前置通知，限流校验 |
| `RepeatSubmitAspect` | `@RepeatSubmit` | `yuex-common-idempotent` | 前置+后置，防重复提交 |
| `DataPermissionPointcutAdvisor` | `@DataPermission` | `yuex-common-mybatis` | 前置设置数据权限上下文 |

---

## 校验注解

项目在标准 Jakarta Validation 之外，额外扩展了以下自定义校验注解：

| 注解 | 来源模块 | 说明 |
|------|----------|------|
| `@Xss` | `yuex-common-core` | 禁止 HTML 脚本注入 |
| `@JsonPattern` | `yuex-common-json` | 校验字符串是否为合法 JSON (可限制 Object/Array) |
| `@EnumPattern` | `yuex-common-core` | 校验值是否在枚举类中 |
| `@DictPattern` | `yuex-common-core` | 校验值是否为有效字典条目 |

### 校验分组 (用于 `@Validated`)

```java
// 接口类在 yuex-common-core/validate/ 下
@Validated(AddGroup.class)   // 新增场景
@Validated(EditGroup.class)  // 修改场景
@Validated(QueryGroup.class) // 查询场景
```

### 使用示例

```java
public class SysUser {
    @Xss(message = "不允许包含脚本")
    private String remark;

    @EnumPattern(type = UserType.class, fieldName = "code")
    private String userType;

    @DictPattern(dictType = "sys_user_sex")
    private String sex;

    @JsonPattern(jsonType = JsonType.OBJECT)
    private String configJson;
}
```

---

## 工具类一览

> 所有工具类在使用前请先检查 — 避免重复造轮子。

### yuex-common-core 核心工具

| 工具类 | 包路径 | 说明 |
|--------|--------|------|
| `DateUtils` | `core.utils` | 日期处理 (扩展 Commons Lang)，支持多种格式解析与计算 |
| `DesensitizedUtils` | `core.utils` | 字符串脱敏 (扩展 Hutool)，自定义前缀/后缀可见位数 |
| `MapstructUtils` | `core.utils` | 对象转换 (封装 MapStruct Plus Converter) — 支持 bean、List、Map 互转 |
| `MessageUtils` | `core.utils` | i18n 消息获取，从 Spring MessageSource 取翻译 |
| `NetUtils` | `core.utils` | 网络工具 (扩展 Hutool)，IPv4/IPv6 检测与校验 |
| `ObjectUtils` | `core.utils` | 空安全操作 (扩展 Hutool)，如 `notNullGetter(obj, getter)` |
| `ServletUtils` | `core.utils` | Servlet 操作 — 获取客户端 IP、参数 Map、设置响应头、Session 管理 |
| `SpringUtils` | `core.utils` | Spring 上下文 (扩展 Hutool)，获取 Bean、AOP 代理、虚拟线程检测 |
| `StreamUtils` | `core.utils` | Stream 集合操作 — filter、findFirst、join、toMap、toList、groupBy 等函数式方法 |
| `StringUtils` | `core.utils` | 字符串处理 (扩展 Commons Lang) |
| `TreeBuildUtils` | `core.utils` | 树构建 (扩展 Hutool `TreeUtil`) — 支持多根节点、叶子节点提取 |
| `ValidatorUtils` | `core.utils` | 编程式 Jakarta Validation 校验 |
| `FileUtils` | `core.utils.file` | 文件操作 (扩展 Hutool) — 下载文件名编码、MIME 类型常量 |
| `MimeTypeUtils` | `core.utils.file` | MIME 类型常量及允许的文件扩展名 |
| `AddressUtils` | `core.utils.ip` | IP 地址转地理位置 |
| `RegionUtils` | `core.utils.ip` | ip2region 集成 (支持 IPv4 + IPv6 xdb 数据库) |
| `ReflectUtils` | `core.utils.reflect` | 反射工具 — 支持点号路径调用 getter (如 `"user.dept.name"`) |
| `RegexUtils` | `core.utils.regex` | 正则工具 (扩展 Hutool) |
| `RegexValidator` | `core.utils.regex` | 预编译正则校验 — 字典类型、身份证后6位、QQ号 |
| `SqlUtil` | `core.utils.sql` | SQL 注入防护 — `escapeOrderBySql()`、关键字过滤 |

### 其他关键通用类

| 类 | 模块 | 说明 |
|----|------|------|
| `R<T>` | `yuex-common-core` | 统一响应体 — `R.ok(data)` / `R.fail(code, msg)` |
| `ServiceException` | `yuex-common-core` | 通用业务异常 |
| `LoginUser` | `yuex-common-core` | 登录用户模型 |
| `GlobalConstants` | `yuex-common-core` | Redis Key 前缀 (限流/防重/锁) |
| `HttpStatus` | `yuex-common-core` | HTTP 状态码常量 |
| `CacheConstants` / `CacheNames` | `yuex-common-core` | 缓存 Key 与缓存名 |
| `YmlPropertySourceFactory` | `yuex-common-core` | 支持 `@PropertySource` 加载 YAML |

---

## 全局常量

### `Constants` — 框架通用常量
```java
Constants.DEFAULT_PAGE_NUM    // 默认页码: 1
Constants.DEFAULT_PAGE_SIZE   // 默认每页条数: 10
Constants.ADMIN_ID            // 管理员用户 ID
```

### `GlobalConstants` — Redis Key 前缀
```java
GlobalConstants.RATE_LIMIT_KEY      // 限流 key 前缀
GlobalConstants.REPEAT_SUBMIT_KEY   // 防重复提交 key 前缀
GlobalConstants.GLOBAL_REDIS_KEY    // 全局 key 前缀: "yuex:"
GlobalConstants.RPC_MAPPER_KEY      // RPC Mapper 扫描包
```

### `CacheConstants` / `CacheNames` — 缓存配置
```java
CacheConstants.LOGIN_TOKEN_KEY  // 登录 token 缓存前缀
CacheNames.USER                // 用户信息缓存
CacheNames.DICT                // 字典数据缓存
CacheNames.CONFIG              // 系统参数缓存
CacheNames.SYS_CONFIG_TREE     // 多级配置节点缓存（#30d，按 ID / 配置键存单个节点，供 key→名称翻译用，键缓存带 key: 前缀；页面「刷新缓存」清空）
```

### `SystemConstants` — 系统常量（角色 roleKey / 配置键）
```java
SystemConstants.SUPER_ADMIN_ROLE_KEY  // 超级管理员角色 roleKey: "superadmin"（权限判定的唯一依据：持有该角色即视为超管）
SystemConstants.ADMIN_ROLE_KEY        // 管理员角色 roleKey: "admin"（初始化脚本种子角色，拥有全部菜单权限）
SystemConstants.APP_USER_ROLE_KEY     // 散户默认角色 roleKey: "app_user"（用户端注册自动授予，不分配菜单）
SystemConstants.SUPER_ADMIN_ID        // 超级管理员账号 ID: 1L（仅初始化脚本/无登录态兜底使用，不要用于权限判定）
SystemConstants.CONFIG_KEY_INIT_PASSWORD              // 用户初始密码参数键: "sys.user.initPassword"（登录密码等于它且开关开启时强制改密）
SystemConstants.CONFIG_KEY_FORCE_CHANGE_INIT_PASSWORD // 初始密码强制修改开关参数键: "sys.user.forceChangeInitPwd"（true 开 / false 关）
```

### `DeptCategoryConstants` — 部门类别编码
```java
DeptCategoryConstants.COMPANY     // 公司（顶级）
DeptCategoryConstants.DEPARTMENT  // 部门
DeptCategoryConstants.CENTER      // 中心
DeptCategoryConstants.FACTORY     // 工厂
DeptCategoryConstants.WORKSHOP    // 车间 / 工段
DeptCategoryConstants.UNIT        // 装置 / 单元
DeptCategoryConstants.TEAM        // 班组
```

### `HttpStatus` — HTTP 状态码
```java
HttpStatus.SUCCESS = 200;
HttpStatus.BAD_REQUEST = 400;
HttpStatus.UNAUTHORIZED = 401;
HttpStatus.NEED_CHANGE_INIT_PWD = 602; // 需要先修改初始密码（登录密码为系统初始密码，强制改密前返回）
```

### `RegexConstants` — 正则常量
```java
RegexConstants.CRON             // Cron 表达式
RegexConstants.IPV4             // IPv4
RegexConstants.PHONE            // 手机号
```

### `FlowNotifyConstants` — 流程站内信跳转地址

`cn.yuex.biz.flow.constant`，流程通知消息（站内信）的 PC / App 跳转地址。

```java
FlowNotifyConstants.FLOW_TODO_URL            // PC 流程待办页 /flow/flowTodo（通知审批人看新任务）
FlowNotifyConstants.FLOW_INITIATED_URL       // PC 我的发起页 /flow/flowInitiated（通知发起人看结果）
```

### `AiConstants` — AI 模块参数键与限制

`cn.yuex.ai.constant`，`sys_config` 只保留功能总开关，其余模型参数在 `biz_ai_config` 表；
这里放默认值（配置表字段为空时兜底）、SSE 事件名与业务限制。

```java
AiConstants.CONFIG_KEY_ENABLED               // ai.enabled（唯一留在 sys_config 的开关）
AiConstants.DEFAULT_BASE_URL                 // 默认服务地址 https://api.deepseek.com
AiConstants.DEFAULT_MODEL                    // 默认模型 deepseek-chat
AiConstants.DEFAULT_SYSTEM_PROMPT            // 内置客服人设（配置表 system_prompt 为空时使用）
AiConstants.YES / NO                         // 是否标记（复用字典 sys_yes_no）
AiConstants.STATUS_ENABLED / STATUS_DISABLED // 启用/停用（复用字典 sys_normal_disable）
AiConstants.SSE_EVENT_CONVERSATION           // SSE 事件：会话建立（conversation/reference/delta/done/error）
AiConstants.CONTENT_MAX_LENGTH               // 单条提问最大 4000 字
AiConstants.CHUNK_MAX_LENGTH                 // 知识切片最大 400 字
```

---

## 异常体系

> **核心原则**: 业务代码只抛异常，不写 try-catch。所有异常由 Spring `@RestControllerAdvice` 全局处理器统一拦截，转为 `R.fail()` 响应。这样业务代码保持干净，错误处理统一可控。

---

### 异常类继承树

```
RuntimeException
│
├── ServiceException                           — 🔥 通用业务异常（最常用，46+ 处抛出行）
│
├── SseException                               — SSE 推送异常（预留，GlobalExceptionHandler 单独处理）
│
├── OssException                               — OSS 对象存储异常
│
└── BaseException (抽象基类)                     — 支持 i18n 的异常基类
    ├── UserException                           — 用户认证/登录异常
    │   ├── CaptchaException                    — 验证码错误
    │   └── CaptchaExpireException              — 验证码过期
    └── FileException                           — 文件操作异常（预留基类）
        ├── FileSizeLimitExceededException      — 文件大小超限（预留）
        └── FileNameLengthLimitExceededException — 文件名过长（预留）
```

---

### 异常速查表

| 异常类 | 模块 | 用途 | 使用频率 | 选择时机 |
|--------|------|------|----------|----------|
| **`ServiceException`** | `yuex-common-core` | 通用业务逻辑错误 | ⭐⭐⭐⭐⭐ 最常用 | 默认首选，90% 的业务错误场景用这个 |
| **`UserException`** | `yuex-common-core` | 用户认证/登录相关 | ⭐⭐⭐ 常用 | 登录流程中的用户相关错误 |
| **`CaptchaException`** | `yuex-common-core` | 验证码校验失败 | ⭐⭐ 偶尔 | 验证码错误时 |
| **`CaptchaExpireException`** | `yuex-common-core` | 验证码已过期 | ⭐⭐ 偶尔 | 验证码过期时 |
| **`OssException`** | `yuex-common-oss` | OSS 存储操作失败 | ⭐⭐ 偶尔 | 文件上传/下载/删除出错时 |
| **`SseException`** | `yuex-common-core` | SSE 推送异常 | ⭐ 预留 | （预留，当前代码中未主动抛出） |
| **`FileException`** | `yuex-common-core` | 文件操作异常基类 | — 预留 | （预留基类，不直接使用） |
| **`FileSizeLimitExceededException`** | `yuex-common-core` | 文件大小超限 | — 预留 | （预留，不直接使用） |
| **`FileNameLengthLimitExceededException`** | `yuex-common-core` | 文件名过长 | — 预留 | （预留，不直接使用） |
| **`BaseException`** | `yuex-common-core` | 支持 i18n 的抽象基类 | — 基类 | 需要国际化错误消息时继承它 |

---

### 1. `ServiceException` — 通用业务异常（首选）

**适用场景**: 90% 的业务错误。数据校验失败、权限不足、状态不允许、操作冲突等。

**构造方法**:

| 构造器 | 说明 | 示例 |
|--------|------|------|
| `new ServiceException("消息")` | 简单错误消息 | `new ServiceException("不允许操作超级管理员用户")` |
| `new ServiceException("消息", code)` | 带错误码 | `new ServiceException("自动注入异常", HttpStatus.HTTP_UNAUTHORIZED)` |
| `new ServiceException("消息{}", args...)` | 带占位符参数 | `new ServiceException("修改用户{}信息失败", userName)` |

**使用示例**:

```java
// ✅ 简单消息 — 最常用
throw new ServiceException("不允许操作超级管理员用户");

// ✅ 带参数 — 使用 {} 占位符
throw new ServiceException("修改用户{}信息失败", user.getUserName());

// ✅ 带错误码 — 会返回 R.fail(code, message)
throw new ServiceException("自动注入异常 => " + e.getMessage(), HttpStatus.HTTP_UNAUTHORIZED);

// ✅ 从异常包装
throw new ServiceException("导入失败：" + e.getMessage());
```

**典型使用位置** (46+ 处):

| 场景 | 模块 | 示例 |
|------|------|------|
| 超级管理员保护 | `yuex-system` | `"不允许操作超级管理员用户"` |
| 数据权限校验 | `yuex-system` | `"没有权限访问用户数据！"` |
| 角色保护 | `yuex-system` | `"不允许使用系统内置管理员角色标识符!"` |
| 删除前关联检查 | `yuex-system` | `"{}已分配，不能删除!"` |
| 参数校验 | `yuex-common-mybatis` | `"排序参数有误"` |
| 日期校验 | `yuex-common-core` | `"结束日期不能早于开始日期"` |
| 限流触发 | `yuex-common-ratelimiter` | 限流超限时自动抛出 |
| 防重触发 | `yuex-common-idempotent` | 重复提交时自动抛出 |
| 权限实现缺失 | `yuex-common-satoken` | `"PermissionService 实现类不存在"` |
| 自动注入失败 | `yuex-common-mybatis` | `"自动注入异常 => ..."` |

**GlobalExceptionHandler 处理逻辑**:
- 若 `code != null` → `R.fail(code, message)`
- 若 `code == null` → `R.fail(message)`

---

### 2. `UserException` — 用户认证/登录异常

**适用场景**: 登录认证流程中的用户状态错误（用户不存在、已停用、密码错误次数超限等）。

**特点**: 继承 `BaseException`，错误消息通过 i18n key 查找，支持国际化。

**构造方法**:

| 构造器 | 说明 |
|--------|------|
| `new UserException("i18n.key", args...)` | 通过 i18n key 获取消息 |

**使用示例**:

```java
// ✅ 登录失败 — 用户不存在
throw new UserException("user.not.exists", username);

// ✅ 登录失败 — 用户已停用
throw new UserException("user.blocked", username);

// ✅ 注册失败
throw new UserException("user.register.error");
throw new UserException("user.register.save.error", username);

// ✅ 密码错误次数过多
throw new UserException(loginType.getRetryLimitExceed(), maxRetryCount, lockTime);

// ✅ 密码错误（还剩 N 次机会）
throw new UserException(loginType.getRetryLimitCount(), errorNumber);
```

**i18n key 参考**（定义在 `messages.properties`）:
- `user.not.exists` — 用户不存在
- `user.blocked` — 用户已停用
- `user.register.error` — 注册失败
- `user.register.save.error` — 保存注册信息失败
- `user.jcaptcha.error` — 验证码错误
- `user.jcaptcha.expire` — 验证码过期
- `user.password.retry.limit.exceed` — 密码错误次数超限
- `user.password.retry.limit.count` — 密码错误（还剩 N 次）

> 💡 **如何扩展**: 在 `messages.properties` 中添加新的 key，然后 `throw new UserException("新的key", args...)`。

**GlobalExceptionHandler 处理逻辑**: `BaseException.getMessage()` → 调用 `MessageUtils.message(code, args)` 解析 i18n → `R.fail(message)`

---

### 3. `CaptchaException` — 验证码错误

**适用场景**: 图片验证码/SMS 验证码校验不匹配时。

```java
// 继承自 UserException，无参构造，i18n key = "user.jcaptcha.error"
throw new CaptchaException();
```

**典型使用位置**:
- `SysRegisterService` — 注册时验证码错误
- `PasswordAuthStrategy` — 密码登录时验证码错误

---

### 4. `CaptchaExpireException` — 验证码过期

**适用场景**: 图片验证码/SMS 验证码/邮箱验证码已过期时。

```java
// 继承自 UserException，无参构造，i18n key = "user.jcaptcha.expire"
throw new CaptchaExpireException();
```

**典型使用位置**:
- `SysRegisterService` — 注册时验证码过期
- `PasswordAuthStrategy` — 密码登录时验证码过期
- `SmsAuthStrategy` — SMS 登录时验证码过期
- `EmailAuthStrategy` — 邮箱登录时验证码过期

---

### 5. `OssException` — OSS 对象存储异常

**适用场景**: 文件上传/下载/删除等 OSS 操作失败时。

**模块**: `yuex-common-oss`

```java
// 构造: new OssException(String msg)
throw new OssException("文件存储服务类型无法找到!");
throw new OssException("系统异常, '" + configKey + "'配置信息不存在!");
throw new OssException("上传文件失败，请检查配置信息:[" + e.getMessage() + "]");
throw new OssException("文件下载失败，错误信息:[" + e.getMessage() + "]");
throw new OssException("删除文件失败，请检查配置信息:[" + e.getMessage() + "]");
```

**典型使用位置**:
- `OssFactory` — OSS 配置缺失或服务类型未找到
- `OssClient` — 上传/下载/删除操作失败

**GlobalExceptionHandler 处理逻辑**: 没有专门的 `@ExceptionHandler`，由 `RuntimeException` 或 `Exception` 兜底处理 → `R.fail("发生未知异常，请联系管理员")`

> ⚠️ **注意**: `OssException` 目前没有专门的 handler，建议在 OSS 模块中添加一个 `OssExceptionHandler` 来返回更友好的错误信息。

---

### 6. `BaseException` — i18n 异常基类

**适用场景**: 当需要**自定义新的异常类**且错误消息需要**国际化支持**时，继承此类。

**字段说明**:

| 字段 | 类型 | 说明 |
|------|------|------|
| `module` | String | 模块名（如 "user"、"file"） |
| `code` | String | i18n 消息 key |
| `args` | Object[] | i18n 消息参数 |
| `defaultMessage` | String | 当 code 为空时的兜底消息 |

**getMessage() 逻辑**: 若 `code` 非空 → `MessageUtils.message(code, args)` 解析 i18n；否则返回 `defaultMessage`。

**如何扩展** — 创建新的异常子类:

```java
// 示例: 新建一个支付异常
public class PayException extends BaseException {
    public PayException(String code, Object... args) {
        super("pay", code, args, null);
    }
}

// 使用
throw new PayException("pay.balance.insufficient", userId, requiredAmount);
```

然后在 `messages.properties` 中添加:
```properties
pay.balance.insufficient=用户{0}余额不足，需要{1}元
```

---

### 7. 预留异常（暂不使用）

以下异常类已定义但项目中**暂无主动抛出代码**，属于预留或由外部库触发：

| 异常 | 说明 |
|------|------|
| `SseException` | SSE 推送异常 — `GlobalExceptionHandler` 中有专门 handler（返回 401），但代码中无 `throw new` |
| `FileException` | 文件操作异常基类 — `FileSizeLimitExceededException` 和 `FileNameLengthLimitExceededException` 的父类 |
| `FileSizeLimitExceededException` | 文件大小超限 — i18n key 已定义在 `messages.properties` 中 |
| `FileNameLengthLimitExceededException` | 文件名过长 — i18n key 已定义在 `messages.properties` 中 |

---

### 8. 框架自动抛出的异常（第三方库触发）

以下异常由第三方框架在特定条件下**自动抛出**，项目代码中一般不手动 `throw`。开发者需了解它们的触发机制，以便在合适的场景下利用或避免。

---

#### 8.1 `DuplicateKeyException` — 数据库唯一键冲突

| 属性 | 内容 |
|------|------|
| **来源** | `org.springframework.dao.DuplicateKeyException`（Spring JDBC） |
| **触发机制** | MyBatis 执行 INSERT/UPDATE 时违反数据库 UNIQUE 约束或主键冲突，Spring 自动将 JDBC 的 `SQLIntegrityConstraintViolationException` 包装为此异常 |
| **处理** | `MybatisExceptionHandler` → `R.fail(409, "数据库中已存在该记录")` |
| **开发者操作** | ❌ 不需要手动抛出。如需自定义错误消息，在 Service 层提前检查唯一性后 `throw new ServiceException(...)` |

```java
// ✅ 推荐：在 Service 层提前检查，给出友好提示
if (userService.existsByUserName(username)) {
    throw new ServiceException("用户名已存在");
}
userMapper.insert(user); // 走到这里就不会触发 DuplicateKeyException

// ❌ 不推荐：依赖数据库约束兜底 → 前端显示"数据库中已存在该记录"还不够友好
```

---

#### 8.2 `NotLoginException` — 未登录 / Token 无效

| 属性 | 内容 |
|------|------|
| **来源** | `cn.dev33.satoken.exception.NotLoginException`（Sa-Token） |
| **触发机制** | ① **`SaInterceptor` 全局拦截**（主要机制）：`SecurityConfig` 中注册的拦截器对 `/**` 所有请求调用 `StpUtil.checkLogin()`，Token 无效时自动抛出；② **手动调用** `StpUtil.checkLogin()`；③ **`@SaCheckLogin` 注解** |
| **处理** | `SaTokenExceptionHandler` → `R.fail(401, "认证失败，无法访问系统资源")` |
| **排除路径** | 静态资源 (`*.html/*.css/*.js`)、`/error`、`/api-docs`、SSE 路径 |

**项目代码中明确抛出的 2 处**（客户端 ID 校验）:

```java
// SecurityConfig.java — 客户端ID与Token不匹配
throw NotLoginException.newInstance(StpUtil.getLoginType(),
    "-100", "客户端ID与Token不匹配", StpUtil.getTokenValue());

// PlusWebSocketInterceptor.java — WebSocket 握手时客户端ID校验
throw NotLoginException.newInstance(StpUtil.getLoginType(),
    "-100", "客户端ID与Token不匹配", StpUtil.getTokenValue());
```

---

#### 8.3 `NotPermissionException` — 缺少接口权限

| 属性 | 内容 |
|------|------|
| **来源** | `cn.dev33.satoken.exception.NotPermissionException`（Sa-Token） |
| **触发机制** | 控制器方法上标注了 `@SaCheckPermission("system:user:add")`，`SaInterceptor` 在处理请求时自动校验，用户缺少对应权限字符串时抛出 |
| **处理** | `SaTokenExceptionHandler` → `R.fail(403, "没有访问权限，请联系管理员授权")` |

**使用方式（全部通过注解）**:

```java
// 几乎所有 Controller 方法都标注了
@SaCheckPermission("system:user:list")
@GetMapping("/list")
public TableDataInfo<SysUser> list(SysUser user, PageQuery pageQuery) { ... }

// 多权限 OR 关系
@SaCheckPermission(value = {"system:user:add", "system:user:edit"}, mode = SaMode.OR)
@PostMapping("/save")
public R<Void> save(@RequestBody SysUser user) { ... }
```

> 💡 **新建 Controller 时**：只需在方法上加 `@SaCheckPermission("模块:表:操作")`，权限校验和异常处理都是自动的。

---

#### 8.4 `NotRoleException` — 缺少角色

| 属性 | 内容 |
|------|------|
| **来源** | `cn.dev33.satoken.exception.NotRoleException`（Sa-Token） |
| **触发机制** | 控制器方法上标注了 `@SaCheckRole("admin")`，用户不拥有对应角色时抛出 |
| **处理** | `SaTokenExceptionHandler` → `R.fail(403, "没有访问权限，请联系管理员授权")` |

**使用方式**（目前仅菜单管理模块使用）:

```java
// 仅超级管理员可操作
@SaCheckRole(SystemConstants.SUPER_ADMIN_ROLE_KEY)
@PostMapping("/add")
public R<Void> add(@RequestBody SysMenu menu) { ... }

// 角色 + 权限组合
@SaCheckRole(value = {SystemConstants.SUPER_ADMIN_ROLE_KEY}, mode = SaMode.OR)
@SaCheckPermission("system:menu:list")
@GetMapping("/list")
public R<List<SysMenu>> list(Long menuId) { ... }
```

---

#### 8.5 `LockFailureException` — 分布式锁获取失败

| 属性 | 内容 |
|------|------|
| **来源** | `com.baomidou.lock.exception.LockFailureException`（lock4j） |
| **触发机制** | 方法上标注了 `@Lock4j`，在 `acquireTimeout`（默认 3 秒）内未能获取到分布式锁时，lock4j AOP 切面自动抛出 |
| **处理** | `RedisExceptionHandler` → `R.fail(503, "业务处理中，请稍后再试...")` |
| **全局配置** | `lock4j.acquire-timeout: 3000`（3 秒），`lock4j.expire: 30000`（30 秒） |

**使用方式**:

```java
// 基础用法 — 防止并发操作
@Lock4j
@PostMapping("/clean")
public R<Void> clean() { ... }

// 按业务 key 加锁 + 自定义超时
@Lock4j(keys = {"#dataName"}, acquireTimeout = 10000)
@PostMapping("/importTableSave")
public R<Void> importTableSave(String dataName) { ... }
```

> 💡 **注意**: 分布式锁获取失败时前端收到 HTTP 503，需在前端做友好提示或自动重试。

---

#### 8.6 `SmsBlendException` — 短信发送失败

| 属性 | 内容 |
|------|------|
| **来源** | `org.dromara.sms4j.api.exception.SmsBlendException`（sms4j） |
| **触发机制** | 调用 `SmsFactory.getSmsBlend("config1").sendMessage(...)` 时，sms4j 与短信服务商通信失败（网络错误、配置错误、余额不足等） |
| **处理** | `SmsExceptionHandler` → `R.fail(500, "短信发送失败，请稍后再试...")` |

**使用方式**:

```java
// CaptchaController.java — 发送短信验证码
SmsBlend smsBlend = SmsFactory.getSmsBlend("config1");
SmsResponse smsResponse = smsBlend.sendMessage(phonenumber, templateId, map);
// 如果失败，sms4j 自动抛出 SmsBlendException → SmsExceptionHandler 统一处理
```

---

#### 框架异常速查表

| 异常 | 来源框架 | 触发方式 | HTTP 响应 |
|------|----------|----------|-----------|
| `DuplicateKeyException` | Spring JDBC | 数据库唯一键冲突 → MyBatis → Spring 自动包装 | `R.fail(409, "数据库中已存在该记录")` |
| `NotLoginException` | Sa-Token | `SaInterceptor` 全局拦截 → `checkLogin()` | `R.fail(401, "认证失败")` |
| `NotPermissionException` | Sa-Token | `@SaCheckPermission` 注解 → `SaInterceptor` 自动校验 | `R.fail(403, "没有访问权限")` |
| `NotRoleException` | Sa-Token | `@SaCheckRole` 注解 → `SaInterceptor` 自动校验 | `R.fail(403, "没有访问权限")` |
| `LockFailureException` | lock4j | `@Lock4j` 注解 → AOP 切面获取锁超时 | `R.fail(503, "业务处理中")` |
| `SmsBlendException` | sms4j | `smsBlend.sendMessage()` 调用 → 服务商接口失败 | `R.fail(500, "短信发送失败")` |

---

### 全局异常处理器一览

所有异常通过 Spring `@RestControllerAdvice` 统一处理，分布在 5 个模块中：

#### ① `GlobalExceptionHandler` — 核心处理器

**位置**: `yuex-common-web` → `cn.yuex.common.web.handler.GlobalExceptionHandler`

| 捕获的异常 | 响应 | 说明 |
|-----------|------|------|
| `HttpRequestMethodNotSupportedException` | `R.fail(405, msg)` | 请求方法不支持 (GET/POST 错误) |
| **`ServiceException`** | `R.fail(code, msg)` 或 `R.fail(msg)` | 业务异常（根据 code 是否为 null 区分） |
| **`SseException`** | `R.fail(401, "认证失败")` + HTTP 401 | SSE 推送鉴权失败 |
| `ServletException` | `R.fail("发生未知异常")` | Servlet 层未知异常 |
| **`BaseException`** | `R.fail(e.getMessage())` | i18n 异常（UserException 等均走此 handler） |
| `MissingPathVariableException` | `R.fail("请求路径中缺少必需的路径变量[...]")` | 路径变量缺失 |
| `MethodArgumentTypeMismatchException` | `R.fail("请求参数类型不匹配...")` | 参数类型转换失败 |
| `NoHandlerFoundException` | `R.fail(404, "请求地址不存在")` | 404 |
| `IOException` | 静默忽略（SSE 场景）或日志记录 | SSE 连接断开不报错 |
| `AsyncRequestTimeoutException` | 空操作 | SSE 超时正常现象，忽略 |
| `RuntimeException` | `R.fail("发生未知异常")` | 兜底 — 未明确处理的运行时异常 |
| `Exception` | `R.fail("发生系统异常")` | 最终兜底 |
| `BindException` | `R.fail(错误信息)` | `@Valid` 表单校验失败 |
| `ConstraintViolationException` | `R.fail(错误信息)` | 方法参数校验失败 |
| `MethodArgumentNotValidException` | `R.fail(错误信息)` | `@Valid` + `@RequestBody` 校验失败 |
| `HandlerMethodValidationException` | `R.fail(错误信息)` | Spring 6.x 方法参数校验 |
| `JsonParseException` | `R.fail(400, "JSON 解析失败")` | JSON 格式错误 |
| `HttpMessageNotReadableException` | `R.fail(400, "请求参数格式错误")` | 请求体不可读 |
| `ExpressionException` | `R.fail(500, "SpEL解析失败")` | SpEL 表达式错误 |

#### ② `MybatisExceptionHandler` — MyBatis 异常

**位置**: `yuex-common-mybatis` → `cn.yuex.common.mybatis.handler.MybatisExceptionHandler`

| 捕获的异常 | 响应 | 说明 |
|-----------|------|------|
| `DuplicateKeyException` | `R.fail(409, "数据库中已存在该记录")` | 唯一键冲突 |
| `MyBatisSystemException` | 根因分析后返回对应错误 | 自动识别 `NotLoginException` / `CannotFindDataSourceException` |

#### ③ `SaTokenExceptionHandler` — 权限异常

**位置**: `yuex-common-satoken` → `cn.yuex.common.satoken.handler.SaTokenExceptionHandler`

| 捕获的异常 | 响应 | 说明 |
|-----------|------|------|
| `NotPermissionException` | `R.fail(403, "没有访问权限")` | 缺少接口权限 |
| `NotRoleException` | `R.fail(403, "没有访问权限")` | 缺少角色 |
| `NotLoginException` | `R.fail(401, "认证失败")` | 未登录或 Token 过期 |

#### ④ `SmsExceptionHandler` — 短信异常

**位置**: `yuex-common-sms` → `cn.yuex.common.sms.handler.SmsExceptionHandler`

| 捕获的异常 | 响应 | 说明 |
|-----------|------|------|
| `SmsBlendException` (sms4j) | `R.fail(500, "短信发送失败")` | 第三方短信服务异常 |

#### ⑤ `RedisExceptionHandler` — 分布式锁异常

**位置**: `yuex-common-redis` → `cn.yuex.common.redis.handler.RedisExceptionHandler`

| 捕获的异常 | 响应 | 说明 |
|-----------|------|------|
| `LockFailureException` (lock4j) | `R.fail(503, "业务处理中，请稍后再试")` | 分布式锁获取失败 |

---

### 开发者决策指南

**自己抛出的异常** — 按以下决策树选择：

```
需要自己抛出异常？
│
├─ 是通用的业务逻辑错误？
│   └─ ✅ throw new ServiceException("描述", args...)
│       → 权限不足、数据不存在、状态不允许、参数不合法...
│       → 90% 的情况都选这个
│
├─ 是用户登录/认证相关错误？
│   └─ ✅ throw new UserException("i18n.key", args...)
│       → 用户不存在、已停用、密码错误超限...
│       → 需要国际化时继承 BaseException
│
├─ 是验证码错误/过期？
│   └─ ✅ throw new CaptchaException() / CaptchaExpireException()
│       → UserException 的子类，自动绑定 i18n key
│
├─ 是 OSS 文件操作失败？
│   └─ ✅ throw new OssException("描述")
│
├─ 需要新建一个异常大类？
│   └─ ✅ 继承 BaseException，添加 i18n key
│       → 例如: PayException、OrderException...
│
└─ 都不匹配？
    └─ ✅ throw new ServiceException("描述")
        → ServiceException 永远是安全的后备选择
```

**框架自动抛出的异常** — 无需手动抛出，但要知道何时触发：

```
框架会自动抛出什么异常？
│
├─ Sa-Token 相关（注解驱动，自动触发）
│   ├─ @SaCheckPermission → NotPermissionException → R.fail(403)
│   ├─ @SaCheckRole → NotRoleException → R.fail(403)
│   └─ SaInterceptor / checkLogin() → NotLoginException → R.fail(401)
│
├─ MyBatis / 数据库相关
│   └─ INSERT/UPDATE 唯一键冲突 → DuplicateKeyException → R.fail(409)
│
├─ lock4j 分布式锁
│   └─ @Lock4j 获取锁超时 → LockFailureException → R.fail(503)
│
└─ sms4j 短信服务
    └─ sendMessage() 失败 → SmsBlendException → R.fail(500)
```

**反模式** ❌：

```java
// ❌ 不要自己 try-catch 吞掉异常
try {
    doSomething();
} catch (Exception e) {
    log.error(e);  // 只记日志不处理 = 吞异常
}

// ❌ 不要返回 null 或错误码来表示错误
if (user == null) {
    return null;  // 调用方不知道发生了什么
}

// ❌ 不要手动抛出框架异常（让框架自己处理）
throw new DuplicateKeyException("...");   // 这是 Spring 的事
throw new NotLoginException("...");       // 这是 Sa-Token 的事

// ✅ 正确：直接抛异常，交给全局处理器
if (user == null) {
    throw new ServiceException("用户不存在");
}
```

---

## 枚举类

| 枚举 | 位置 | 说明 |
|------|------|------|
| `BizBusinessType` | `core.enums` | 业务类型（站内信 `sys_message.business_type`）：当前模板未接入业务类型，枚举值已清空、保留 `code`/`info` 字段骨架（字典 `biz_business_type` 类型保留、数据清空） |
| `DeviceType` | `core.enums` | 设备类型: PC(`pc`) / APP(`app`) / H5(`h5`) / ANDROID(`android`) / IOS(`ios`) / XCX(`xcx`) / SOCIAL(`social`) |
| `LoginType` | `core.enums` | 登录类型: PASSWORD / EMAIL / SMS / SOCIAL / XCX |
| `MessageReadFlag` | `core.enums` | 消息已读状态: UNREAD(未读) / READ(已读)，对应字典 `sys_message_read_flag` |
| `ConfigTreeType` | `core.enums` | 配置类型（配置域）：当前模板未启用多级配置，枚举值已清空、保留 `code`/`info` 字段骨架与文件占位（启用时补充枚举值，并按字典 `sys_config_tree_type` 初始化字典、菜单） |
| `MessageType` | `core.enums` | 消息类型: BIZ(业务) / FLOW(流程) |
| `QuickEntryLinkType` | `core.enums` | 常用功能跳转类型: ROUTE(站内路由) / EXTERNAL(外链) |
| `UserStatus` | `core.enums` | 用户状态: OK / DISABLE / DELETED |
| `UserType` | `core.enums` | 用户类型: SYS_USER(本企业用户) / APP_USER(散户) |
| `SensitiveStrategy` | `sensitive.core` | 脱敏策略枚举 (17 种) — 见 [@Sensitive 章节](#4-sensitive--数据脱敏) |
| `AlgorithmType` | `encrypt.enumd` | 加密算法: BASE64 / AES / RSA / SM2 / SM4（字段级 `@EncryptField` 使用） |
| `ApiEncryptAlgorithm` | `encrypt.enumd` | 接口加解密算法: RSA(Base64) / SM2(Hex，C1C3C2)，仅 `api-decrypt` 使用 |
| `EncodeType` | `encrypt.enumd` | 编码类型: BASE64 / HEX |
| `BusinessType` | `log.enums` | 业务操作类型 (INSERT/DELETE/UPDATE...) |
| `OperatorType` | `log.enums` | 操作人类别 (MANAGE/MOBILE) |
| `LimitType` | `ratelimiter.annotation` | 限流类型 (DEFAULT/IP/CLUSTER) |
| `JsonType` | `json.validate` | JSON 校验类型 (OBJECT/ARRAY) |
| `FlowNodeType` | `biz.flow.enums` | 流程节点类型: START(开始) / APPROVAL(审批) / END(结束) |
| `ApproverType` | `biz.flow.enums` | 审批人类型: USER(指定成员) / ROLE(指定角色) / EXPR(表达式) |
| `ApproveMode` | `biz.flow.enums` | 审批方式: SINGLE(单人) / ALL(会签) / ANY(或签) |
| `FlowStatus` | `biz.flow.enums` | 流程定义状态: ENABLED(启用) / DISABLED(停用) |
| `FlowInstanceStatus` | `biz.flow.enums` | 流程实例状态: RUNNING(进行中) / APPROVED(已通过) / REJECTED(已驳回) / CANCELED(已撤销) |
| `TaskStatus` | `biz.flow.enums` | 任务状态: PENDING(待办) / APPROVED(已通过) / REJECTED(已驳回) / TRANSFERRED(已转办) / CANCELED(已撤销) / NOT_REACHED(未到达) / SKIPPED(已跳过) |
| `ExtFieldType` | `biz.flow.enums` | 拓展字段类型: TEXT / IMAGE / FILE / JSON |
| `HistoryAction` | `biz.flow.enums` | 历史操作类型: SUBMIT(发起) / RESUBMIT(重新提交) / APPROVE(通过) / REJECT(驳回) / TRANSFER(转办) / CANCEL(撤销) |
| `FlowBusinessType` | `biz.flow.enums` | 流程业务类型：当前模板未接入流程业务类型，枚举值已清空、保留 `code`/`info` 字段骨架与 `ofCode()`（字典 `biz_flow_business_type` 类型保留、数据清空） |
| `AiMessageRole` | `ai.enums` | AI 消息角色: SYSTEM(系统) / USER(用户) / ASSISTANT(助手)，取值与 OpenAI 协议 `role` 一致直接透传 |
| `AiMessageStatus` | `ai.enums` | AI 消息状态: SUCCESS(成功) / FAILED(失败：模型报错或客户端提前断开) |

---

# 配置参考

### 后端 profile

| Profile | 说明 | MySQL | Redis | SnailJob |
|---------|------|-------|-------|----------|
| `dev`（Maven 默认） | 开发环境 | `8.145.57.225:3687/yuex-vue` | localhost:6379 | 关闭 |
| `prod` | 生产环境 | `localhost:3306/ry-vue` ⚠️ 上游模板未改 | localhost:6379 | 开启 |
| `local` | ⚠️ 不可用，见下 | — | — | — |

> - Profile 由 Maven 资源过滤 `@profiles.active@` 注入（`application.yml`），`dev` 经 `pom.xml` 的 `<activeByDefault>true</activeByDefault>` 生效。
> - **`local` 不可用**：`pom.xml` 中定义了该 profile，但 `yuex-admin/src/main/resources/` 下**没有 `application-local.yml`**，激活后会因找不到配置而启动失败。
> - **`prod` 的数据源仍是上游模板**（`localhost:3306/ry-vue`，`root/root`），未接真实库，上生产前必须替换。
> - ⚠️ `dev` 直连公网库且为明文弱口令（`ccsa`/`ccsa`，写在 `application-dev.yml` 中并已纳入版本控制），建议改为环境变量注入。

---

# 部署运维

### Docker Compose (推荐)

```bash
cd script/docker
docker-compose up -d
# 启动: MySQL 8.0 + Nginx + Redis 7.2 + MinIO + yuex-server×2 + Monitor + SnailJob
```

### 手动部署

```bash
# 后端 JAR
cd yuex-admin
mvn clean package -P prod
java -jar target/yuex-admin.jar
```

### 数据库支持

仅支持 MySQL 8.0。`script/sql/` 下的主库 MySQL 方言脚本：

| 脚本 | 内容 |
|------|------|
| `ry_vue_5.X.sql` | 应用库全量安装脚本（main 分支基线 **V4** = V3 + `20261203` 增量折叠，34 张表：结构 + 最基础系统种子数据；不含业务数据与演示数据） |
| `ry_job.sql` | SnailJob 调度中心 schema（基线 V1，23 张 `sj_*` 表，与业务表同库；仅 `sj_namespace` / `sj_group_config` / `sj_job` / `sj_system_user` 4 张配置表带数据） |
| `20261204_flow_audit_fix.sql` | **增量脚本**：流程模块字段加宽（`current_node_ids` / `candidate_ids`）+ 待办/已办/我的发起排序索引；唯一约束以注释形式给出（需先查重）。**存量库需手工执行**，空库导入 V4 后也要执行 |
| `20261204_ai_module.sql` | **增量脚本**：AI 智能客服 5 张业务表（配置/会话/消息/知识文档/知识切片）+ `sys_config` 总开关 `ai.enabled` + 「AI 助手」菜单与 `ai:config:*` / `ai:knowledge:*` 权限点（并授予「管理员」角色）；建表用 `IF NOT EXISTS`、种子/菜单/开关按条件判重，**可重复执行**；若存量库曾把 `ai.*` 参数写在 `sys_config`，会自动迁移到默认配置行并删除旧参数。默认关闭且密钥为空，配好密钥后再开启 |

> **演示数据独立存放，不属于主库安装/增量脚本**：`script/demo/20261204_flow_approver_demo.sql`，仅在开发/演示库按需执行（**勿在生产执行**）。内容为普通用户角色（`normal_user`）+ 三个测试账号 `flowtest/flowtest2/flowtest3`（密码均 `Flow@123456`）+「请假审批」与「请假审批（会签/或签演示）」两个流程定义 + 5 条演示实例（待办/已驳回/会签中/或签中/或签完成）+ 演示任务拓展（json/image/file/text 四种）。执行后若字典缓存未刷新，清 Redis key `sys_dict` 或在「字典管理」点刷新缓存；演示图片/文本附件在 `plus-ui/public/demo/`。
>
> AI 演示知识库同样独立存放：`script/demo/20261204_ai_knowledge_demo.sql`（5 篇系统使用说明，正文不足 400 字各一片；可重复执行，**勿在生产执行**）。导入后如需按最新切片规则重算，调 `POST /ai/knowledge/rebuildChunks`。

> 应用库脚本在 main 分支已整理为**单文件全量安装**：`ry_vue_5.X.sql` 当前为 **V4** —— 在 V3（已折叠 `20261021` 流程条目判定表、`20261026` 流程节点 `pick_assignee`、`20261117` `app.version` 参数、`20261127` 初始密码强制修改开关）基础上，又折叠了 `20261203_clean_dead_menu_and_add_default_roles` 增量：清理死按钮菜单与「字典数据」隐藏路由、内置「管理员 / 散户」角色（管理员持全部菜单，散户注册自动授予）、清空业务类型字典数据、多级配置增加全局唯一且可为空的 `config_key` 列。种子数据只保留根部门 100、admin 用户、超级管理员/管理员/散户角色与通用菜单/字典/参数/OSS/客户端/常用功能配置。**V4 之后新增的变更（如本仓库的 `20261204_flow_audit_fix.sql`）通过 `script/sql/` 下的增量脚本追加，不回改全量脚本**。

> 仓库中**不存在** Oracle / PostgreSQL / SQL Server 的建表脚本（CLAUDE.md 规则 6 明确「仅保留 MySQL 方言」）。

---

## 内置功能清单

| 功能     | 模块 | 说明                                  |
|----------|------|---------------------------------------|
| 用户管理 | `yuex-system` | 用户 CRUD + 部门/角色/岗位分配        |
| 部门管理 | `yuex-system` | 树形组织机构                          |
| 岗位管理 | `yuex-system` | 职务管理                              |
| 菜单管理 | `yuex-system` | 菜单/按钮权限配置                     |
| 角色管理 | `yuex-system` | 角色权限 + 数据权限分配               |
| 字典管理 | `yuex-system` | 键值对字典维护                        |
| 参数管理 | `yuex-system` | 系统动态参数 (可刷新缓存)             |
| 通知公告 | `yuex-system` | 公告发布维护                          |
| 消息通知 | `yuex-system` | 站内信（业务/流程消息通知，按接收人落库） |
| 操作日志 | `yuex-common-log` | 操作日志自动记录与查询                |
| 登录日志 | `yuex-system` | 登录日志查询                          |
| 文件管理 | `yuex-common-oss` | OSS 文件上传/下载/删除                |
| 在线用户 | `yuex-system` | 在线用户监控 + 强制踢出               |
| 定时任务 | `yuex-job` | SnailJob 分布式任务调度               |
| 代码生成 | `yuex-generator` | 多数据源 CRUD 代码生成 (Java+Vue+SQL) |
| API 文档 | `yuex-common-doc` | SpringDoc 自动生成 (按模块分组)       |
| 服务监控 | `yuex-monitor-admin` | Spring Boot Admin 集群监控            |
| 缓存监控 | `yuex-system` | Redis 缓存信息查询                    |
| 使用案例 | `yuex-demo` | 框架功能演示                          |
| 审批流 | `yuex-biz` | 流程定义/节点、待办/已办/我的发起、会签/或签/转办/重提、站内信通知、审批任务拓展 |
| AI 智能客服 | `yuex-ai` | 大模型多轮对话（SSE 流式）、会话留存、知识库切片与关键词召回（RAG）、引用来源；管理端/用户端双接口 |

---

## 关键设计模式

1. **AOP 切面 + 注解驱动** — 日志、限流、防重、数据权限均通过注解声明式使用，业务代码零侵入
2. **MyBatis 拦截器自动处理** — 字段加密 (`@EncryptField`) 在持久层完全透明
3. **Jackson 序列化器扩展** — 脱敏 (`@Sensitive`)、翻译 (`@Translation`) 在 JSON 序列化时自动应用
4. **SpEL 表达式支持** — `@RateLimiter`、`@DataPermission` 支持 Spring 表达式语言动态计算
5. **事件驱动架构** — `@Log` 通过 Spring 事件异步记录日志，不阻塞主线程

---

## 项目现状与优化建议（2026-12-04）

### 现状快照

| 项 | 现状 |
|---|---|
| 代码规模 | 642 个 Java 文件；24 个 `yuex-common-*` 子模块；5 个业务模块；34 张应用表 + 23 张 SnailJob 表 |
| 测试 | 仅 `yuex-admin` 下 4 个示例单测；`yuex-system` / `yuex-biz` 无单测，流程无集成测试 |
| 编译 | `mvn -pl yuex-admin -am -DskipTests compile` 通过；`mvn test` 仅覆盖示例测试 |
| 流程模块 | P0/P1 审计问题已修复；会签/或签/转办/重提/通知可用；业务接入、App 端、客户端接口尚未落地 |
| 配置 | dev/prod 的数据库、Redis、JWT、RSA/SM2 私钥仍在 yml 中 |
| TODO/FIXME | 约 38 处（流程状态回写、认证策略、演示模块等） |
| 文档 | 流程模块梳理/修复记录见 [`docs/flow-module-2026-12-04.md`](docs/flow-module-2026-12-04.md) |

### 优化建议（按优先级）

| 优先级 | 项 | 现状 / 风险 | 建议 |
|---|---|---|---|
| **P0** | 生产数据源 | `application-prod.yml` 仍指向 `jdbc:mysql://localhost:3306/ry-vue`，账号 `root/root` | 改成实际库名与最小权限账号，并用环境变量/配置中心注入，避免误连、弱口令 |
| **P0** | 敏感配置硬编码 | DB/Redis 密码、`jwt-secret-key`、RSA/SM2 私钥、MQ 密码直接写在 yml | 外置到环境变量/配置中心/KMS；生产禁止使用仓库内默认密钥；上线前轮换 |
| **P1** | 测试覆盖 | 业务模块无测试，流程状态机/并发/鉴权无回归保护 | 先补 `yuex-biz` 流程集成测试（H2 或 Testcontainers：start/approve/reject/resubmit/会签/或签/越权），再补 system 核心 service 单测 |
| **P1** | 流程业务接入 | `FlowBusinessType` 空枚举、`FlowStatusListener` 四个分支 TODO、`FlowApproveValidator` 零实现、无 `/client/flow/**` | 按 `docs/flow-module-2026-12-04.md` §4 接入第一个业务；移动审批单独立项，不要复用超管兜底 |
| **P1** | 生产通知可靠性 | dev MQ 指向 `192.168.101.60`，broker 不可用时依赖降级落库 | 生产明确 MQ 开关与 broker；保留「发送失败落库」；建议补 outbox + 补偿 Job 与失败告警 |
| **P2** | 流程核心类过大 | `BizFlowServiceImpl` 约 1443 行，命令/查询/建链/SpEL/通知编排混在一起 | 拆 `FlowCommandService` / `FlowQueryService` / `FlowChainBuilder`，先补测试再拆 |
| **P2** | 流程范围扩展 | 无并行网关、加签/减签、抄送、委托、超时提醒、表单字段权限 | 按业务优先级分批；超时提醒可先用 SnailJob 扫 `assign_time`；复杂并行再评估 Flowable/Camunda |
| **P2** | 观测性 | 只有操作日志与请求耗时日志；无业务指标/告警 | 增加流程耗时、待办堆积、通知失败、MQ 死信等指标与告警 |
| **P3** | CI/依赖治理 | 无 CI 配置；依赖版本靠人工维护 | 加 CI（后端 `mvn compile`/`test` + 前端 `npm run build:prod`），定期做依赖漏洞与版本检查 |
| **P3** | 演示数据 | 已与主库 SQL 分离到 `script/demo/` | 保持该边界；演示脚本只允许在开发/演示库执行 |

> 维护约定：`script/sql/` 只放主库安装/增量脚本；演示数据只放 `script/demo/`；流程行为变更必须同步 README「流程引擎行为约定」与 `docs/flow-module-2026-12-04.md`。

---

> 🤖 Generated with [Claude Code](https://claude.com/claude-code)
