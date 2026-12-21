package cn.axdxa.common.excel.core;

/**
 * Excel 图片列存图器
 *
 * <p>{@link cn.axdxa.common.excel.annotation.ExcelImage} 标注的字段，导入时从单元格读到的图片字节
 * 由本接口存到业务侧（OSS、本地文件、数据库、转 Base64 …），返回值再写回该字段 ——
 * 字段类型固定为 String，返回值因此也是 String。</p>
 *
 * <p>与导出侧的 {@link ExcelImageResolver} 对称：excel 模块只负责「把图片从单元格里读出来 +
 * 把返回值写回字段」，图片存哪由业务方实现本接口决定，excel 模块不依赖任何存储。</p>
 *
 * <p>实现方需自行处理失败：抛出的异常会被 {@link ExcelImageImportListener} 记为该行导入失败，
 * 不影响其余行；返回 {@code null} 表示该字段留空（不覆盖原值）。</p>
 *
 * <p><b>一段列区间内多图</b>：图片列的表头横跨多列（{@code @ExcelImage(columns = n)}）时，监听器
 * 按该行这一整段列区间收集全部图片（浮动的、WPS / Excel 365 嵌入单元格的都算），逐张调用
 * {@link #upload}，各次返回值再用英文逗号拼接后写回字段；{@link #rollback} 同样按张回调
 * （参数是单次 {@code upload} 的返回值，不是拼好的整串），实现方不必自己拆逗号。</p>
 *
 * <p><b>回滚</b>：存好图不等于导入成功 —— 图片上传发生在 JSR-303 校验与落库之前（图片列的
 * {@code @NotBlank} 正是靠上传后的回填值才能校验），所以校验失败、落库失败的行会把已经存进去的
 * 图片留成无引用的孤儿数据。监听器会在行失败时按字段回调 {@link #rollback}，由实现决定怎么清理。</p>
 *
 * @author axdxa
 * @see ExcelImageImportListener
 */
@FunctionalInterface
public interface ExcelImageUploader {

    /**
     * 保存图片字节，返回写回字段的值
     *
     * @param fieldName 图片列的字段名（如 idCardFront），供实现按列区分命名或走不同存储
     * @param bytes     图片字节
     * @return 写回字段的值（典型是 OSS ID）；返回 null 表示该字段留空
     */
    String upload(String fieldName, byte[] bytes);

    /**
     * 回滚 {@link #upload} 存进去的图片（行导入失败时由监听器回调）
     *
     * <p>默认空实现：不实现它，失败行留下的图片就会成为无引用的孤儿数据（典型是刚上传却没人引用的
     * OSS 对象）。实现方只要按当初的返回值把东西删掉即可，无需关心是谁失败、失败在哪一步。</p>
     *
     * <p>实现方<b>不必也不能在这里兜异常</b>：回调发生在行已经失败之后，抛出会盖掉真正的失败原因，
     * 所以监听器对每次回调都做了兜底 —— 记 warn 日志、继续回滚本行其余字段。清理失败只影响孤儿数据，
     * 不该把「已失败的行」再变成「报错信息错乱的行」。</p>
     *
     * <p>调用保证：仅对<b>本行</b>{@link #upload} 的返回值回调（多图时每张一次），每个值最多一次；
     * 成功的行不会触发。</p>
     *
     * @param fieldName 图片列的字段名（与 {@link #upload} 的第一个参数一致）
     * @param value     写回字段的值（即 {@link #upload} 的返回值）
     */
    default void rollback(String fieldName, String value) {
    }
}
