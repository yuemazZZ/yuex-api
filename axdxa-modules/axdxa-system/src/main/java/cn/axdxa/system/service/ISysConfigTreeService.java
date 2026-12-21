package cn.axdxa.system.service;

import cn.hutool.core.lang.tree.Tree;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.system.domain.bo.SysConfigTreeBo;
import cn.axdxa.system.domain.vo.SysConfigTreeVo;

import java.util.Collection;
import java.util.List;

/**
 * 多级配置Service接口
 *
 * @author axdxa
 * @date 2026-09-20
 */
public interface ISysConfigTreeService {

    /**
     * 查询多级配置
     *
     * @param id 主键
     * @return 多级配置
     */
    SysConfigTreeVo queryById(Long id);

    /**
     * 按配置键查询多级配置
     *
     * <p>配置键（{@code sys_config_tree.config_key}）可为空且全局唯一，
     * 供业务按 key 引用配置节点（如 {@code @Translation} 的 key→名称翻译按行调用它）。</p>
     *
     * @param configKey 配置键
     * @return 多级配置；不存在返回 null
     */
    SysConfigTreeVo queryByConfigKey(String configKey);

    /**
     * 分页查询多级配置列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 多级配置分页列表
     */
    TableDataInfo<SysConfigTreeVo> queryPageList(SysConfigTreeBo bo, PageQuery pageQuery);

    /**
     * 查询符合条件的多级配置列表
     *
     * @param bo 查询条件
     * @return 多级配置列表
     */
    List<SysConfigTreeVo> queryList(SysConfigTreeBo bo);

    /**
     * 查询多级配置树形结构（节点键为 id/label/parentId/weight/children）
     *
     * <p>传 {@code configType} 返回该配置域的整棵树；传 {@code id} 返回以该节点为根的子树（含自己），
     * 配置域由该节点反查（会覆盖同时传入的 configType）；都不传则返回所有域的树。</p>
     *
     * @param bo 查询条件
     * @return 树形结构列表（id 不存在时返回空列表）
     */
    List<Tree<Long>> queryTree(SysConfigTreeBo bo);

    /**
     * 新增多级配置
     *
     * @param bo 多级配置
     * @return 是否新增成功
     */
    Boolean insertByBo(SysConfigTreeBo bo);

    /**
     * 修改多级配置
     *
     * @param bo 多级配置
     * @return 是否修改成功
     */
    Boolean updateByBo(SysConfigTreeBo bo);

    /**
     * 校验并批量删除多级配置信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);

    /**
     * 清空多级配置缓存
     */
    void resetConfigTreeCache();
}
