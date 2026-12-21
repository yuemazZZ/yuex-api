package cn.axdxa.system.service;

import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.system.domain.bo.MyQuickEntryBo;
import cn.axdxa.system.domain.bo.SysQuickEntryBo;
import cn.axdxa.system.domain.vo.SysQuickEntryVo;

import java.util.Collection;
import java.util.List;

/**
 * 常用功能Service接口
 *
 * <p>分两组能力：上半部分为管理员维护条目目录的 CRUD；下半部分为每个登录用户操作自己的个性化列表。</p>
 *
 * @author axdxa
 * @date 2026-09-13
 */
public interface ISysQuickEntryService {

    /**
     * 查询常用功能条目
     *
     * @param entryId 主键
     * @return 常用功能条目
     */
    SysQuickEntryVo queryById(Long entryId);

    /**
     * 分页查询常用功能条目列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 常用功能条目分页列表
     */
    TableDataInfo<SysQuickEntryVo> queryPageList(SysQuickEntryBo bo, PageQuery pageQuery);

    /**
     * 查询符合条件的常用功能条目列表
     *
     * @param bo 查询条件
     * @return 常用功能条目列表
     */
    List<SysQuickEntryVo> queryList(SysQuickEntryBo bo);

    /**
     * 新增常用功能条目
     *
     * @param bo 常用功能条目
     * @return 是否新增成功
     */
    Boolean insertByBo(SysQuickEntryBo bo);

    /**
     * 修改常用功能条目
     *
     * @param bo 常用功能条目
     * @return 是否修改成功
     */
    Boolean updateByBo(SysQuickEntryBo bo);

    /**
     * 校验并批量删除常用功能条目信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);

    /**
     * 查询当前登录人首页实际展示的常用功能
     *
     * <p>已按权限过滤，并叠加该用户的个性化覆盖（显隐与排序）。</p>
     *
     * @return 当前登录人的常用功能列表
     */
    List<SysQuickEntryVo> queryMyEntries();

    /**
     * 查询当前登录人可选的常用功能全集
     *
     * <p>已按权限过滤，供「编辑常用功能」弹窗展示可选项；与 {@link #queryMyEntries()} 的差集即被隐藏的条目。</p>
     *
     * @return 当前登录人可选的常用功能列表
     */
    List<SysQuickEntryVo> queryMyOptional();

    /**
     * 保存当前登录人的常用功能选择
     *
     * @param bo 用户选中的条目（列表顺序即展示顺序）
     * @return 是否保存成功
     */
    Boolean saveMyEntries(MyQuickEntryBo bo);

    /**
     * 恢复当前登录人的常用功能为管理员配置的默认集
     *
     * @return 是否恢复成功
     */
    Boolean resetMyEntries();

}
