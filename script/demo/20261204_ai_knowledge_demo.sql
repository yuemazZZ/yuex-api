-- ----------------------------
-- AI 智能客服 - 演示知识库数据（2026-12-04）
--
-- ⚠️ 勿在生产执行。演示数据独立于主库，只用于本地/测试环境体验知识库召回。
-- 内容来源：本仓库 README 的功能说明，可按实际系统继续补充。
-- 可重复执行：先按固定 ID 删除本脚本自己的数据，再重新插入。
-- 导入后如需按最新切片规则重算，调用管理端接口 POST /ai/knowledge/rebuildChunks。
-- ----------------------------

delete from biz_ai_knowledge_chunk where knowledge_id in (
  900000000000000001, 900000000000000002, 900000000000000003,
  900000000000000004, 900000000000000005
);
delete from biz_ai_knowledge where knowledge_id in (
  900000000000000001, 900000000000000002, 900000000000000003,
  900000000000000004, 900000000000000005
);

-- ----------------------------
-- 知识文档（正文均在 400 字以内，导入后每篇正好一个切片）
-- ----------------------------
insert into biz_ai_knowledge (knowledge_id, title, category, content, keywords, chunk_count, status, remark, create_dept, create_by, create_time, update_by, update_time) values
(900000000000000001, '登录与找回密码', '登录认证',
 '管理端在登录页输入账号、密码和验证码登录。初始密码由参数 sys.user.initPassword 决定（默认 123456）；参数 sys.user.forceChangeInitPwd 开启时，首次登录必须先修改初始密码。忘记密码请联系管理员在「用户管理」中重置。散户账号只能访问用户端页面，不能登录管理端。',
 '登录,密码,初始密码,忘记密码,重置密码,验证码,散户', 1, '0', '演示数据',
 100, 1, now(), 1, now()),

(900000000000000002, '站内信与消息通知', '消息通知',
 '站内信会写入消息中心，同时通过 SSE 实时推送，页面右上角消息图标显示未读数量。消息类型分为业务消息与流程消息，点击消息可跳转到对应的业务页面。实时推送连接由前端自动建立，连接断开后重连即可，历史消息仍保留在消息中心。',
 '站内信,消息,通知,未读,消息中心,SSE,提醒', 1, '0', '演示数据',
 100, 1, now(), 1, now()),

(900000000000000003, '首页常用功能（快捷入口）', '常用功能',
 '首页的常用功能可以自行选择：点击「编辑常用功能」，勾选需要的条目并拖动排序，保存后只影响自己的首页；点「恢复默认」可以回到管理员配置的默认集合。可选的条目目录由管理员在系统管理里维护，没有权限的条目不会显示。',
 '常用功能,快捷入口,首页,排序,恢复默认,编辑', 1, '0', '演示数据',
 100, 1, now(), 1, now()),

(900000000000000004, '审批流程怎么发起和处理', '审批流程',
 '业务单据发起审批后，审批人在「我的待办」中处理，可以同意、驳回、转办；会签节点需要全部审批人通过，或签节点任意一人通过即可。驳回时可以选择退回发起人或退回指定节点。撤销由发起人在「我的发起」中操作，只有进行中的流程可以撤销，已结束的流程不能再撤销。',
 '审批,流程,待办,发起,同意,驳回,转办,会签,或签,撤销', 1, '0', '演示数据',
 100, 1, now(), 1, now()),

(900000000000000005, '账号权限与角色菜单', '权限管理',
 '用户、角色、菜单权限都在「系统管理」中维护。给角色分配菜单后，该角色下的用户才能看到对应页面和按钮。接口权限点形如 system:user:list，未被授权的调用会返回 403。调整权限后，用户需要重新登录才会生效。',
 '账号,权限,角色,菜单,按钮,403,重新登录', 1, '0', '演示数据',
 100, 1, now(), 1, now());

-- ----------------------------
-- 切片（一篇文章一个切片；正文与知识文档保持一致）
-- ----------------------------
insert into biz_ai_knowledge_chunk (chunk_id, knowledge_id, chunk_index, title, keywords, content, char_count, create_dept, create_by, create_time, update_by, update_time)
select 900000000000000101, knowledge_id, 0, title, keywords, content, char_length(content), 100, 1, now(), 1, now()
from biz_ai_knowledge where knowledge_id = 900000000000000001;

insert into biz_ai_knowledge_chunk (chunk_id, knowledge_id, chunk_index, title, keywords, content, char_count, create_dept, create_by, create_time, update_by, update_time)
select 900000000000000102, knowledge_id, 0, title, keywords, content, char_length(content), 100, 1, now(), 1, now()
from biz_ai_knowledge where knowledge_id = 900000000000000002;

insert into biz_ai_knowledge_chunk (chunk_id, knowledge_id, chunk_index, title, keywords, content, char_count, create_dept, create_by, create_time, update_by, update_time)
select 900000000000000103, knowledge_id, 0, title, keywords, content, char_length(content), 100, 1, now(), 1, now()
from biz_ai_knowledge where knowledge_id = 900000000000000003;

insert into biz_ai_knowledge_chunk (chunk_id, knowledge_id, chunk_index, title, keywords, content, char_count, create_dept, create_by, create_time, update_by, update_time)
select 900000000000000104, knowledge_id, 0, title, keywords, content, char_length(content), 100, 1, now(), 1, now()
from biz_ai_knowledge where knowledge_id = 900000000000000004;

insert into biz_ai_knowledge_chunk (chunk_id, knowledge_id, chunk_index, title, keywords, content, char_count, create_dept, create_by, create_time, update_by, update_time)
select 900000000000000105, knowledge_id, 0, title, keywords, content, char_length(content), 100, 1, now(), 1, now()
from biz_ai_knowledge where knowledge_id = 900000000000000005;
