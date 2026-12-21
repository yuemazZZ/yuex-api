# CLAUDE.md

> **ccsa-axd-api** — Axdxa-Vue-Plus 后端服务。本文档是 AI 辅助开发的约束与指南，所有代码生成与修改必须遵守。

---

## 项目概述

- **技术栈**: Spring Boot 4.1 + MyBatis Plus + Sa-Token + Redisson + SnailJob
- **Java**: 21（已启用虚拟线程），入口类 `cn.axdxa.AxdxaApplication`（`axdxa-admin/`）
- **包根路径**: `cn.axdxa`
- **许可证**: MIT
- **前端**: 见姊妹仓库 **ccsa-axd-front**（管理端 `plus-ui/`、用户端 `plus-ui-client/`）

### 模块结构

```
axdxa-admin/          # 🚀 启动模块（端口 8899）
axdxa-common/         # 📦 25 个公共子模块（core/enums/exception/utils/constant/...）
axdxa-modules/        # 🧩 业务模块（system/biz/job/generator）
axdxa-extend/         # 🔌 扩展服务（monitor-admin/snailjob-server）
docs/                 # 📄 方案与设计文档（如法规条款解析与检索方案）
script/
  ├── bin/           # 启停脚本
  ├── docker/        # Docker Compose
  └── sql/           # 主库安装/增量 SQL（MySQL 基线，postgres/ 为 PostgreSQL 方言镜像；只放主库脚本）
```

---

## 核心原则（必须遵守）

### 1. 写代码必须加注释

**所有新增的类、接口、方法、字段都必须有注释**，注释使用中文，风格与现有代码一致：

- **类/接口**: `/** 一句话描述 */` + `@author axdxa`
- **字段**: 每个字段上方 `/** 字段含义 */`
- **公开方法**: `/** 方法描述 */` + `@param` / `@return`（有参数/返回值时）
- **复杂逻辑**: 方法体内用 `//` 行注释解释关键步骤

```java
/** 用户状态枚举 */
@Getter
@AllArgsConstructor
public enum UserStatus {
    /** 正常 */
    OK("0", "正常"),
    /** 停用 */
    DISABLE("1", "停用"),
    /** 删除 */
    DELETED("2", "删除");

    private final String code;
    private final String info;
}
```

### 2. 不要重复造轮子

**写任何代码前，先检查项目中是否已有现成实现**。以下是常见的"已有轮子"清单，新增功能前务必对照：

| 需求 | 已有实现 | 位置 |
|------|----------|------|
| 字符串工具 | `StringUtils`（继承 commons-lang3） | `cn.axdxa.common.core.utils` |
| 日期工具 | `DateUtils`（继承 commons-lang3） | `cn.axdxa.common.core.utils` |
| 对象转换 | `MapstructUtils` / `ObjectUtils` | `cn.axdxa.common.core.utils` |
| 树形构建 | `TreeBuildUtils` | `cn.axdxa.common.core.utils` |
| JSON 处理 | `axdxa-common-json` 模块 | `cn.axdxa.common.json` |
| 统一响应 | `R<T>` | `cn.axdxa.common.core.domain.R` |
| 分页响应 | `TableDataInfo<T>` / `PageQuery` | `cn.axdxa.common.mybatis.core.page` |
| 分页排序 | `PageQuery.build()` 自动处理排序安全 | `PageQuery` |
| 实体基类 | `BaseEntity`（含审计字段） | `cn.axdxa.common.mybatis.core.domain` |
| Mapper 基类 | `BaseMapperPlus<T, V>`（含 selectVo* 方法） | `cn.axdxa.common.mybatis.core.mapper` |
| Controller 基类 | `BaseController`（含 toAjax/redirect） | `cn.axdxa.common.web.core` |
| 业务异常 | `ServiceException` | `cn.axdxa.common.core.exception` |
| i18n 异常 | `BaseException` 子类 | `cn.axdxa.common.core.exception.base` |
| 校验分组 | `AddGroup` / `EditGroup` / `QueryGroup` | `cn.axdxa.common.core.validate` |
| 操作日志 | `@Log` 注解 | `axdxa-common-log` |
| 防重提交 | `@RepeatSubmit` 注解 | `axdxa-common-idempotent` |
| 接口限流 | `@RateLimiter` 注解 | `axdxa-common-ratelimiter` |
| 数据脱敏 | `@Sensitive` 注解 | `axdxa-common-sensitive` |
| 数据翻译 | `@Translation` 注解 | `axdxa-common-translation` |
| 数据权限 | `@DataPermission` / `DataPermissionHelper` | `axdxa-common-mybatis` |
| Excel 导入导出 | `axdxa-common-excel` | `axdxa-common-excel` |
| 分布式锁 | `@Lock4j` 注解 | lock4j |
| OSS 存储 | `OssService` 接口 | `cn.axdxa.common.core.service` |
| 短信发送 | `axdxa-common-sms`（sms4j） | `axdxa-common-sms` |
| 邮件发送 | `axdxa-common-mail` | `axdxa-common-mail` |
| 第三方登录 | `axdxa-common-social`（JustAuth） | `axdxa-common-social` |
| API 加解密 | `@ApiEncrypt` 注解 | `axdxa-common-encrypt` |
| 跨模块数据访问 | 优先 `cn.axdxa.common.core.service.*`，其次对方模块的 service 接口 | 见 README「模块间数据访问规则」 |
| 获取当前登录用户 | `LoginHelper` | `cn.axdxa.common.satoken.utils` |
| Spring 容器 | `SpringUtils` | `cn.axdxa.common.core.utils` |
| 国际化消息 | `MessageUtils` | `cn.axdxa.common.core.utils` |
| 字典校验 | `@DictPattern` | `cn.axdxa.common.core.validate.dicts` |
| 枚举校验 | `@EnumPattern` | `cn.axdxa.common.core.validate.enumd` |

**不确定是否有现成工具时，先搜索 `axdxa-common-core` 和 README 再写新代码。**

### 3. 新增内容必须更新 README

**每次新增以下内容时，必须在根目录 `README.md` 的对应章节同步更新：**

- **枚举类** → `README.md` → 后端开发手册 → "枚举类" 表格
- **常量**（Constants 接口） → `README.md` → 后端开发手册 → "全局常量"
- **公共工具方法** → `README.md` → 后端开发手册 → "工具类一览" 表格
- **异常类** → `README.md` → 后端开发手册 → "异常体系" 速查表
- **自定义注解** → `README.md` → 后端开发手册 → "注解速查表"
- **AOP 切面** → `README.md` → 后端开发手册 → "AOP 切面" 表格
- **校验注解** → `README.md` → 后端开发手册 → "校验注解" 表格

更新格式遵循 README 现有风格：表格 + 包路径 + 说明。不写长篇 PR 描述式的段落。

### 4. 用户端接口路径规则

**用户端（client）接口路径 = 管理端（admin）接口路径 + `/client` 前缀。**

- 管理端 `/system/user/getInfo` → 用户端 `/client/system/user/getInfo`
- 用户端 Controller 类名以 `App` 开头（如 `AppSysUserController`），与管理端 `SysUserController` 区分
- 管理端 Controller 放在 `cn.axdxa.system.controller.admin` 包下（`system`/`monitor` 子包）
- 用户端 Controller 放在 `cn.axdxa.system.controller.client` 包下
- 管理端 `axdxa-admin` 模块的认证接口位于 `cn.axdxa.web.controller.admin`，用户端认证接口位于 `cn.axdxa.web.controller.client`

### 5. 多端用户类型隔离规则

用户类型由 `UserType` 枚举定义：`SYS_USER("sys_user")`（本企业用户）、`APP_USER("app_user")`（散户）。同一 `sys_user` 表存储多类用户，通过 `userType` 字段区分。

| 场景 | 规则 |
|------|------|
| 管理端登录 `/auth/login` | 仅允许 `sys_user`，`app_user` 直接拒绝 |
| 用户端登录 `/client/auth/login` | `app_user` 与 `sys_user` 均可 |
| 用户端注册 `/client/auth/register` | 强制 `userType = app_user`（管理端无注册入口） |
| 访问管理端接口 `/system/**` 等 | `app_user` 一律拒绝（`SecurityConfig` 拦截器统一拦截） |
| 访问用户端接口 `/client/**` | `sys_user` / `app_user` 均可（`/client/**` 已加入 `security.excludes`） |

**核心实现**：`SecurityConfig` 拦截器的 `check()` 中，登录校验后判断 `UserType.APP_USER.equals(LoginHelper.getUserType())` 则抛 `ServiceException`。由于 `/client/**` 已从拦截器排除，该判断仅作用于管理端接口，实现「app_user 有权限也不能访问管理端」而不影响用户端未来鉴权（`SaPermissionImpl` 保持不动）。

### 6. SQL 脚本增量修改规范

数据库结构或字典数据的变更（新增表、新增字段、重命名字段、改默认值、改注释、新增字典等）**不得直接修改** `script/sql/` 下的全量安装脚本（`ry_vue_5.X.sql`、`ry_job.sql`，MySQL 基线）。dev 默认使用 PostgreSQL，`script/sql/postgres/` 下维护与 MySQL 基线逐项对齐的 PostgreSQL 方言脚本（`postgres_ry_vue_5.X.sql`、`postgres_ry_job.sql` 及对应日期增量）；**MySQL 与 PostgreSQL 两套脚本必须同步演进**。

| 场景 | 规则 |
|------|------|
| 新增/修改字段、默认值、注释、字段名 | 写在**新的增量脚本**中，通过 `ALTER TABLE` 在运行时修正；MySQL 与 PostgreSQL 各一份 |
| 新增表 | 写在增量脚本中，通过 `CREATE TABLE` 建立；业务表以 `biz_` 开头（见规则 7） |
| 新增字典类型 / 字典数据 | 写在增量脚本中，`INSERT` 对应 `sys_dict_type` / `sys_dict_data` |
| 增量脚本位置与命名 | MySQL 放 `script/sql/`（如 `20260912_add_xxx.sql`），PostgreSQL 放 `script/sql/postgres/`（加 `postgres_` 前缀，如 `postgres_20261204_flow_audit_fix.sql`）；文件名与文件头注释均**标注日期时间**；ISO 日期文件名天然按字典序排列，可按日期顺序执行 |
| INSERT 写法 | 必须带**显式列名**：`insert into t (a, b) values (...)`；禁止位置式写法（列序变动会静默错位） |
| 主键取值 | 紧随全量安装脚本现有最大值递增，避免与业务/雪花 ID 冲突 |
| PostgreSQL 方言要点 | `tinyint(1)` → `boolean`，`tinyint` → `smallint`，`datetime` → `timestamp`，`decimal` → `numeric`，`text/mediumtext/longtext` → `text`；`sys_notice.notice_content`（Java String）用 `text`；索引/约束名须在 schema 内全局唯一（跨表重名加表名前缀，`sys_dict_type` 唯一键 `dict_type` 命名为 `uk_sys_dict_type_dict_type`）；SnailJob 自增主键用 `GENERATED BY DEFAULT AS IDENTITY` 并保留 `AUTO_INCREMENT` 起始值，`ON UPDATE CURRENT_TIMESTAMP` 用触发器还原；种子 INSERT 的 boolean 值写 `true/false` |

> 含义：MySQL 全量安装脚本保持基线不变，所有演进通过带时间戳的增量脚本完成；存量库需手动执行对应增量脚本才会生效。PostgreSQL 脚本按相同节奏同步（基线 + 日期增量），空库首次安装按 `postgres_ry_vue_5.X.sql` → 日期增量 → `postgres_ry_job.sql` 顺序执行；脚本兼容性/对齐校验须覆盖表、列、类型、默认值、注释、索引、identity 起始值与种子数据。

> **基线重置说明**：main 分支的 `ry_vue_5.X.sql` 已于 **2026-12-04** 整理为 **基线 V5（单文件全量安装）**，并于 **2026-12-17 修订**：当前为 **32 张表**（**移除 AI 模块（5 张 AI 表、AI 菜单/权限点与 AI 配置）、示例模块与全部演示数据，应用表 39 -> 32 张**）。V5 折叠了 `20261203_clean_dead_menu_and_add_default_roles` 等增量：清理死按钮菜单与「字典数据」隐藏路由、内置「管理员/散户」角色（管理员持全部菜单、散户注册自动授予）、清空业务类型字典数据、多级配置增加 `config_key`、流程条目判定表、节点 `pick_assignee`、`app.version`、初始密码强制修改开关。种子数据只保留最基础系统数据（根部门 100、admin 用户、超级管理员/管理员/散户角色、通用菜单/字典/参数/OSS/客户端/常用功能配置，不含业务数据）。`ry_job.sql` 仍为 **基线 V1**（`sj_*` 23 张表，其中仅 3 张配置表带数据）。**自 V5 起**，`script/sql/` 下不再保留已折叠的增量脚本，新变更仍按日期增量脚本追加；演示数据已随 2026-12-17 修订移除，仓库不再维护演示数据；PostgreSQL 基线（`script/sql/postgres/postgres_ry_vue_5.X.sql`）同步为 32 张表。

### 7. 业务表命名规范

业务模块新增数据库表，表名**必须以 `biz_` 开头**（如 `biz_contractor`、`biz_contractor_user`），与系统核心表 `sys_*` 区分。实体类、Mapper、Service 等 Java 命名不受此限制，仅数据库表名需带 `biz_` 前缀。

### 8. 敏感数据脱敏规范

查询接口返回体（VO/DTO）中的**手机号、身份证**字段必须脱敏，使用 `@Sensitive` 注解：

| 字段 | 脱敏方式 |
|------|---------|
| 手机号 | `@Sensitive(strategy = SensitiveStrategy.PHONE)` |
| 身份证 | `@Sensitive(strategy = SensitiveStrategy.ID_CARD)` |

脱敏在 Jackson 序列化返回 JSON 时自动生效；仅当用户查看本人信息（个人中心）时可豁免。

**注意**：`@Sensitive` **只加在返回体（VO）上**；入参（Bo/请求体）不加，数据库仍存明文，脱敏仅在序列化返回时生效。

### 9. Mapper XML 与表一一对应，空着也要建

新增表 / 实体 / Mapper 时，**同时建一个同名 `XxxMapper.xml`**，即使当下没有任何自定义 SQL。位置 `src/main/resources/mapper/<业务域>/`（与 `src/main/java/cn/axdxa/<业务域>/mapper/` 同域），namespace 写 Mapper 全限定名，内容只留根节点：

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<!DOCTYPE mapper
        PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN"
        "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="cn.axdxa.system.mapper.SysQuickEntryMapper">
</mapper>
```

理由：规则「复杂 SQL 写 XML」要求复杂 SQL 写进 XML，先有文件占位，写第一条自定义 SQL 时不必现找目录、现起名、现对 namespace；文件与表一一对应后，查「这张表有没有自定义 SQL」不用满仓库搜。空壳不影响启动（`mapperLocations: classpath*:mapper/**/*Mapper.xml` 扫到空文件不报错）。

### 10. 审批流模块约定

审批流（`cn.axdxa.biz.flow`）是通用引擎，**不要为单个业务改引擎内部规则**，业务接入走扩展点：

| 事项 | 规则 |
|------|------|
| 运行态入口 | 发起/同意/驳回/转办/重提/撤销统一走 `BizFlowService`（`BizFlowServiceImpl`），业务侧不要直接更新 `biz_flow_*` 表 |
| 对象级鉴权 | `approve/reject/transfer` 必须是任务处理人；`chain/taskExt` 只对发起人/链路参与人/流程管理员开放；`rejectTargets` 仅当前待办处理人可查。新增接口必须做同类校验 |
| 接口权限 | 审批动作按「任务归属」判权，不挂 `@SaCheckPermission`；管理端定义/实例/导出按 `flow:*` 权限点控制。两类不要混用 |
| 审批方式 | `single`/`any`：一人通过后同节点其余待办置「已跳过」；`all`：必须全部通过。改任务生成/清理逻辑要同步前端链路展示 |
| 审批人配置 | `approver_type=user/role` 的 ID 数组以**字符串**形式存 JSON（雪花 ID 防 JS 精度截断）；`pickApprover_*` 是引擎保留变量前缀，客户端传入一律剥掉 |
| 业务接入 | 新业务实现 `FlowStatusListener` 状态回写 + `FlowApproveValidator`（如需逐条校验），在 `FlowBusinessType` 增加枚举；不要直接改引擎表 |
| 流程通知 | `FlowNotifyListener` 在 MQ 关闭或发送失败时降级落库 `sys_message` + SSE，不要改回「必须 MQ」；生产需确认 broker 可达 |
| 客户端（App） | 目前 `/flow/**` 仅管理端，`app_user` 不能访问；如要移动审批需新增 `App*FlowController` + `/client/flow/**`，禁止复用 `currentUserIdOrDefault` 的超管兜底 |
| 前端链路 | 管理端链路用 `FlowChain` 组件：折叠态只展示审批人/状态/用时，点击节点查看审批意见与 `task_ext`（text/image/file/json）；流程定义页不传 `instanceId` 时保持纯展示 |

详细梳理与行为约定见 README「流程引擎行为约定」。

---

## 代码风格规范

### Java

#### 格式化（遵循 `.editorconfig`）
- **缩进**: 4 空格，禁止 Tab
- **编码**: UTF-8
- **换行符**: LF
- **行尾**: 去除尾部空格
- **文件末尾**: 保留一个空行（`insert_final_newline = true`）

#### 命名规范
- **类名**: `UpperCamelCase`，POJO 惯例 — 实体不加后缀、BO 后缀 `Bo`、VO 后缀 `Vo`、DTO 后缀 `DTO`
- **方法/字段**: `lowerCamelCase`
- **常量**: `UPPER_SNAKE_CASE`，声明在 `*Constants` 接口中
- **包名**: 全小写，`.` 分隔
- **枚举值**: 英文大写 + 中文 `info` 描述
- **Service 实现类**: `XxxServiceImpl`，接口 `IXxxService`（MyBatis Plus 风格，不用 `I` 前缀时保持一致）
- **Mapper**: `XxxMapper`

#### 类与注解
- 实体使用 Lombok: `@Data`、`@Accessors(chain = true)`（可选）、`@TableName`
- Service 实现: `@Slf4j @RequiredArgsConstructor @Service`，通过 `private final XxxMapper baseMapper` 注入 Mapper
- Controller: `@Validated @RequiredArgsConstructor @RestController @RequestMapping("...")`
- `@Serial private static final long serialVersionUID = 1L` — 所有 `Serializable` 类必备
- 工具类: 私有构造器 + `@Deprecated` 标记（参考 `StringUtils`、`DateUtils`）

#### 导入
- 禁止通配符 `*` 导入（IDE 设置 auto-import 阈值 999）
- 静态导入可用于常量（`import static cn.axdxa.common.core.constant.Constants.*`）

#### 分层规范
```
Controller  →  @SaCheckPermission + @Log + @RepeatSubmit（写操作）
            →  接收 BO，返回 R<T> / TableDataInfo<T>
Service     →  接口方法有 Javadoc，实现用 Wrappers.lambdaQuery()
Mapper      →  extends BaseMapperPlus<Entity, Vo>，使用 selectVo* 系列方法
```

#### 数据验证
- Controller: `@Validated(AddGroup.class) @RequestBody XxxBo` 分组验证
- 编程式: `ValidatorUtils.validate(obj)`
- 不要吞异常，抛 `ServiceException` 代替返回 null/错误码

#### 异常选择决策树
```
业务校验失败、数据冲突 → ServiceException(message)
登录/认证/授权          → UserException / NotLoginException
验证码                  → CaptchaException / CaptchaExpireException
文件/OSS               → FileException / OssException
需要 i18n 支持          → 继承 BaseException 新建异常类
框架自动抛出            → DuplicateKeyException、NotPermissionException 等（由各模块 handler 处理）
```

**绝对禁止**: `catch` 后不做处理（吞异常）、返回错误码代替抛异常、在 Controller 中 try-catch 所有逻辑。

#### 模块间数据访问（硬性规则）
- **禁止** 跨模块直接注入 Mapper / 业务查询写 SQL JOIN 联表 `system` 模块的表（尤其 `sys_user` 用户表、`sys_dept` 部门表）；统计分析场景可以联表
- **可以** 调用对方模块的 service 接口，但**不得**绕过 service 直接注入其 Mapper
- **优先** 使用 `cn.axdxa.common.core.service.*` 包中定义的通用能力接口（用户/部门/角色/字典/参数/OSS 等）；若该包内没有所需能力，直接调用对方模块的 service 接口即可（如 `ISysMessageService`），无需为此新建通用接口
- 示例: 其他模块查用户信息应调用 `UserService.selectUserById()`，不能 `SysUserMapper.selectById()`；写站内信可调用 `ISysMessageService.insertByBo()`

---

## 常用命令

```bash
# 后端启动（需要先启动 Redis；dev 默认 PostgreSQL，prod/存量库用 MySQL）
mvn spring-boot:run -pl axdxa-admin

# 仅编译校验（改完代码先跑，当前最快的回归手段）
mvn -pl axdxa-admin -am -DskipTests compile
mvn -pl axdxa-modules/axdxa-biz -am -DskipTests compile

# 跳过测试打包
mvn clean package -DskipTests

# 运行测试（axdxa-admin 4 个示例单测；axdxa-common-mineru 有 29 个单测，假云端不耗额度）
# 注意：测试源码不纳入版本库（**/src/test/ 已在 .gitignore），仅本地回归使用
mvn test
```

> ⚠️ 测试覆盖仍然很低：`axdxa-system` / `axdxa-biz` 没有单测（仅 `axdxa-common-mineru` 有 29 个单测，且测试源码不入库），流程模块也没有集成测试。改流程、权限、MQ、SQL 时除编译外，必须按 README「流程引擎行为约定」与「项目现状与优化建议」做手工/接口回归。

---

## 开发流程

1. **理解需求** → 确定改动范围和涉及的模块
2. **检查已有轮子** → 搜索 `axdxa-common-core`、`README.md` 确认无重复
3. **编写代码** → 遵循命名、注释、分层规范
4. **更新 README** → 如有新增枚举/常量/工具方法/异常/注解，同步更新 README 对应表格；流程行为变更同步 README「流程引擎行为约定」
5. **自测** → 至少执行 `mvn -pl axdxa-admin -am -DskipTests compile`；涉及流程/权限/MQ 时按验收步骤做接口回归

---

## 参考

- **项目 README**: `README.md`（后端开发手册 + 项目现状与优化建议）
- **流程模块行为约定**: README「数据库表规范 → 流程引擎行为约定」
- **上游项目**: [RuoYi-Vue-Plus](https://gitee.com/dromara/RuoYi-Vue-Plus)
- **`.editorconfig`**: 格式化基准配置
