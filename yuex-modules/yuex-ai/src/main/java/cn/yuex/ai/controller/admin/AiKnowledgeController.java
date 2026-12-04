package cn.yuex.ai.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.yuex.ai.constant.AiConstants;
import cn.yuex.ai.domain.bo.AiKnowledgeBo;
import cn.yuex.ai.domain.vo.AiKnowledgeVo;
import cn.yuex.ai.service.IAiKnowledgeService;
import cn.yuex.common.core.domain.R;
import cn.yuex.common.core.validate.AddGroup;
import cn.yuex.common.core.validate.EditGroup;
import cn.yuex.common.idempotent.annotation.RepeatSubmit;
import cn.yuex.common.log.annotation.Log;
import cn.yuex.common.log.enums.BusinessType;
import cn.yuex.common.mybatis.core.page.PageQuery;
import cn.yuex.common.mybatis.core.page.TableDataInfo;
import cn.yuex.common.web.core.BaseController;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AI 知识库（管理端）
 *
 * <p>知识库是智能客服回答「系统怎么用」的资料源：管理员把操作手册、常见问题录进来，
 * 保存时自动切片，提问时按关键词召回拼进提示词。权限点 {@code ai:knowledge:*} 需要在
 * 菜单管理里配置后才会授予非超管角色。</p>
 *
 * @author yuex
 * @date 2026-12-04
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping(AiConstants.ADMIN_API_PREFIX + "/knowledge")
public class AiKnowledgeController extends BaseController {

    private final IAiKnowledgeService knowledgeService;

    /**
     * 查询知识库列表
     */
    @SaCheckPermission("ai:knowledge:list")
    @GetMapping("/list")
    public TableDataInfo<AiKnowledgeVo> list(AiKnowledgeBo bo, PageQuery pageQuery) {
        return knowledgeService.queryPageList(bo, pageQuery);
    }

    /**
     * 获取知识文档详情
     *
     * @param knowledgeId 知识ID
     */
    @SaCheckPermission("ai:knowledge:query")
    @GetMapping("/{knowledgeId}")
    public R<AiKnowledgeVo> getInfo(@NotNull(message = "知识ID不能为空")
                                    @PathVariable Long knowledgeId) {
        return R.ok(knowledgeService.queryById(knowledgeId));
    }

    /**
     * 新增知识文档
     */
    @SaCheckPermission("ai:knowledge:add")
    @Log(title = "AI知识库", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated(AddGroup.class) @RequestBody AiKnowledgeBo bo) {
        return toAjax(knowledgeService.insertByBo(bo));
    }

    /**
     * 修改知识文档
     */
    @SaCheckPermission("ai:knowledge:edit")
    @Log(title = "AI知识库", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody AiKnowledgeBo bo) {
        return toAjax(knowledgeService.updateByBo(bo));
    }

    /**
     * 删除知识文档
     *
     * @param knowledgeIds 知识ID串
     */
    @SaCheckPermission("ai:knowledge:remove")
    @Log(title = "AI知识库", businessType = BusinessType.DELETE)
    @DeleteMapping("/{knowledgeIds}")
    public R<Void> remove(@NotEmpty(message = "知识ID不能为空")
                          @PathVariable Long[] knowledgeIds) {
        return toAjax(knowledgeService.deleteByIds(List.of(knowledgeIds)));
    }

    /**
     * 重建全部知识切片
     *
     * <p>导入演示数据、手工改过库里的正文后使用；正常增改会实时重建，无需手动调用。</p>
     */
    @SaCheckPermission("ai:knowledge:edit")
    @Log(title = "AI知识库", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PostMapping("/rebuildChunks")
    public R<Integer> rebuildChunks() {
        return R.ok(knowledgeService.rebuildAllChunks());
    }

}
