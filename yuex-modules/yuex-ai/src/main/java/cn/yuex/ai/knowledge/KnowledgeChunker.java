package cn.yuex.ai.knowledge;

import cn.yuex.ai.constant.AiConstants;
import cn.yuex.common.core.utils.StringUtils;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 知识库切片器
 *
 * <p>切片策略：先按句末标点（。！？；）与换行切成句子，再贪心拼接到不超过
 * {@link AiConstants#CHUNK_MAX_LENGTH} 字符；过短的尾块合并回上一块，避免检索到只有几个字的碎片。</p>
 *
 * <p>切片做得好，召回才好：一个切片最好只讲一件事（一个操作步骤、一个常见问题），
 * 管理员录入时用短段落、每段一个要点，效果比长篇大论更好。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class KnowledgeChunker {

    /**
     * 按句末标点或换行切句（保留标点，便于原文回放）
     */
    private static final Pattern SENTENCE_SEPARATOR = Pattern.compile("(?<=[。！？；!?;\\n])");

    /**
     * 切分知识正文
     *
     * @param content   正文
     * @param maxLength 单个切片最大字符数
     * @param minLength 单个切片最小字符数（尾块小于该值且能合并时合并）
     * @return 切片文本列表
     */
    public static List<String> split(String content, int maxLength, int minLength) {
        List<String> chunks = new ArrayList<>();
        if (StringUtils.isBlank(content) || maxLength <= 0) {
            return chunks;
        }
        String normalized = content.replace("\r\n", "\n").replace('\r', '\n').trim();
        List<String> sentences = new ArrayList<>();
        for (String rawSentence : SENTENCE_SEPARATOR.split(normalized)) {
            String sentence = rawSentence.trim();
            if (sentence.isEmpty()) {
                continue;
            }
            // 单句超长（如没有标点的大段文字）时硬切，保证不超过 maxLength
            while (sentence.length() > maxLength) {
                sentences.add(sentence.substring(0, maxLength));
                sentence = sentence.substring(maxLength);
            }
            sentences.add(sentence);
        }
        // 贪心拼接句子
        StringBuilder current = new StringBuilder();
        for (String sentence : sentences) {
            if (current.length() > 0 && current.length() + sentence.length() > maxLength) {
                chunks.add(current.toString());
                current.setLength(0);
            }
            current.append(sentence);
            if (current.length() >= maxLength) {
                chunks.add(current.toString());
                current.setLength(0);
            }
        }
        if (current.length() > 0) {
            chunks.add(current.toString());
        }
        // 尾块过短时尽量并入上一块
        if (chunks.size() > 1) {
            String tail = chunks.get(chunks.size() - 1);
            String previous = chunks.get(chunks.size() - 2);
            if (tail.length() < minLength && previous.length() + tail.length() <= maxLength) {
                chunks.remove(chunks.size() - 1);
                chunks.set(chunks.size() - 1, previous + tail);
            }
        }
        return chunks;
    }

}
