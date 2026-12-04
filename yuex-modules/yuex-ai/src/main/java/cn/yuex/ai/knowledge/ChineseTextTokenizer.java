package cn.yuex.ai.knowledge;

import cn.yuex.common.core.utils.StringUtils;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 中英文混合分词器（关键词召回专用）
 *
 * <p>项目不引第三方中文分词库，中文按「二元组（bigram）」切分：中文里相邻两个字组成的词
 * 命中率足够支撑关键词召回，且零依赖、无词典维护成本。英文/数字按整词切分。
 * 若干疑问词（怎么/如何/请问…）作为停用词剔除，避免它们在不相关文档里制造虚假命中。</p>
 *
 * <p>示例：{@code 怎么修改登录密码} → {@code [修改, 改登, 登录, 录密, 密码]}（「怎么」被剔除，
 * 「么修」因跨词边界保留，由 IDF 加权压低其影响）。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ChineseTextTokenizer {

    /**
     * 英文/数字整词（输入已转小写）
     */
    private static final Pattern ASCII_WORD = Pattern.compile("[a-z0-9_]+");

    /**
     * 连续中文字符段
     */
    private static final Pattern CJK_RUN = Pattern.compile("[\\u4e00-\\u9fa5]+");

    /**
     * 停用词（疑问词与无信息量的词，剔除后不参与打分）
     */
    private static final Set<String> STOP_TERMS = Set.of(
        "怎么", "如何", "什么", "哪里", "哪些", "为什么", "是否", "可以", "请问", "一下", "帮我", "这个", "那个",
        "the", "and", "for", "what", "how", "can", "you", "please"
    );

    /**
     * 分词
     *
     * @param text 待分词文本
     * @return 去重后的词项集合
     */
    public static Set<String> tokenize(String text) {
        Set<String> terms = new LinkedHashSet<>();
        if (StringUtils.isBlank(text)) {
            return terms;
        }
        String lowerText = text.toLowerCase(Locale.ROOT);
        // 1、英文与数字：整词切分，单字符无检索价值
        Matcher asciiMatcher = ASCII_WORD.matcher(lowerText);
        while (asciiMatcher.find()) {
            String word = asciiMatcher.group();
            if (word.length() >= 2 && !STOP_TERMS.contains(word)) {
                terms.add(word);
            }
        }
        // 2、中文：连续汉字段切成相邻二元组
        Matcher cjkMatcher = CJK_RUN.matcher(lowerText);
        while (cjkMatcher.find()) {
            String run = cjkMatcher.group();
            if (run.length() < 2) {
                continue;
            }
            for (int i = 0; i + 1 < run.length(); i++) {
                String bigram = run.substring(i, i + 2);
                if (!STOP_TERMS.contains(bigram)) {
                    terms.add(bigram);
                }
            }
        }
        return terms;
    }

}
