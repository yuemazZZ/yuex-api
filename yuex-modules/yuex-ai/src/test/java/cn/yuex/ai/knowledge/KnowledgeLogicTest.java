package cn.yuex.ai.knowledge;

import cn.yuex.ai.domain.AiKnowledgeChunk;
import cn.yuex.ai.domain.vo.AiReferenceVo;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 知识库纯逻辑单测：分词 / 切片 / 召回打分
 *
 * <p>这三个类不依赖 Spring 与数据库，单独覆盖它们可以在没有模型密钥、没有库的环境下
 * 验证「问得对不对、召回准不准」的核心逻辑。</p>
 *
 * <p>三个 profile 标签都打上：surefire 按 {@code <groups>${profiles.active}</groups>} 过滤，
 * 纯逻辑测试应当无论用哪个 profile 构建都执行。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Tag("dev")
@Tag("prod")
@Tag("local")
class KnowledgeLogicTest {

    @Test
    @DisplayName("中文按二元组切分，疑问词被剔除")
    void tokenizeShouldSplitChineseBigrams() {
        Set<String> terms = ChineseTextTokenizer.tokenize("怎么修改登录密码");
        Assertions.assertTrue(terms.contains("修改"), "应包含「修改」");
        Assertions.assertTrue(terms.contains("登录"), "应包含「登录」");
        Assertions.assertTrue(terms.contains("密码"), "应包含「密码」");
        Assertions.assertFalse(terms.contains("怎么"), "疑问词「怎么」应被剔除");
    }

    @Test
    @DisplayName("英文与数字按整词切分")
    void tokenizeShouldSplitAsciiWords() {
        Set<String> terms = ChineseTextTokenizer.tokenize("DEEPSEEK api_key 配置");
        Assertions.assertTrue(terms.contains("deepseek"), "英文应转小写后保留");
        Assertions.assertTrue(terms.contains("api_key"), "下划线词应保留");
    }

    @Test
    @DisplayName("长文本按最大长度切片，短尾块合并")
    void chunkerShouldSplitWithinMaxLength() {
        String paragraph = "登录系统时输入账号密码，点击登录按钮。";
        StringBuilder content = new StringBuilder();
        for (int i = 0; i < 30; i++) {
            content.append(paragraph);
        }
        List<String> chunks = KnowledgeChunker.split(content.toString(), 400, 60);
        Assertions.assertFalse(chunks.isEmpty(), "长文本应切出至少一个切片");
        for (String chunk : chunks) {
            Assertions.assertTrue(chunk.length() <= 400, "切片长度不能超过上限");
            Assertions.assertFalse(chunk.isBlank(), "切片内容不能为空");
        }
        Assertions.assertTrue(content.toString().replace("\n", "").length()
            >= chunks.stream().mapToInt(String::length).sum() - chunks.size() * 2, "切片应覆盖原文");
    }

    @Test
    @DisplayName("召回按相关度命中，无关提问返回空")
    void scorerShouldHitRelevantChunk() {
        List<AiKnowledgeChunk> chunks = new ArrayList<>();
        chunks.add(buildChunk(1L, "登录与密码", "忘记密码时，在登录页点击「忘记密码」，通过短信验证码重置密码。"));
        chunks.add(buildChunk(2L, "审批流程", "发起审批后，审批人在「我的待办」中处理，支持同意、驳回、转办。"));
        chunks.add(buildChunk(3L, "消息通知", "站内信会推送到消息中心，右上角小铃铛显示未读数量。"));

        List<AiReferenceVo> hit = KnowledgeScorer.score("密码忘了怎么重置", chunks, 3, 0.25D);
        Assertions.assertFalse(hit.isEmpty(), "应召回密码相关切片");
        Assertions.assertEquals(1L, hit.get(0).getKnowledgeId(), "首位应是登录与密码");
        Assertions.assertTrue(hit.get(0).getScore() >= 0.25D, "相关度应不低于阈值");

        List<AiReferenceVo> missed = KnowledgeScorer.score("发票开具流程", chunks, 3, 0.25D);
        Assertions.assertTrue(missed.isEmpty(), "知识库未覆盖的问题不应命中");
    }

    /**
     * 构造测试切片
     *
     * @param knowledgeId 知识ID
     * @param title       标题
     * @param content     正文
     * @return 切片
     */
    private AiKnowledgeChunk buildChunk(Long knowledgeId, String title, String content) {
        AiKnowledgeChunk chunk = new AiKnowledgeChunk();
        chunk.setKnowledgeId(knowledgeId);
        chunk.setChunkIndex(0);
        chunk.setTitle(title);
        chunk.setContent(content);
        chunk.setCharCount(content.length());
        return chunk;
    }

}
