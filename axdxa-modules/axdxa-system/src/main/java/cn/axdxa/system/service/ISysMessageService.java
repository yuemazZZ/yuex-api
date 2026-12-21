package cn.axdxa.system.service;

import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.system.domain.bo.SysMessageBo;
import cn.axdxa.system.domain.vo.SysMessageVo;

import java.util.Collection;
import java.util.List;

/**
 * 消息通知Service接口
 *
 * @author axdxa
 * @date 2026-09-08
 */
public interface ISysMessageService {

    /**
     * 查询消息通知
     *
     * @param messageId 主键
     * @return 消息通知
     */
    SysMessageVo queryById(Long messageId);

    /**
     * 分页查询消息通知列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 消息通知分页列表
     */
    TableDataInfo<SysMessageVo> queryPageList(SysMessageBo bo, PageQuery pageQuery);

    /**
     * 查询符合条件的消息通知列表
     *
     * @param bo 查询条件
     * @return 消息通知列表
     */
    List<SysMessageVo> queryList(SysMessageBo bo);

    /**
     * 分页查询我的消息（仅当前登录人，按接收时间倒序）
     *
     * @param bo        查询条件（readFlag 不传则查全部）
     * @param pageQuery 分页参数
     * @return 我的消息分页列表
     */
    TableDataInfo<SysMessageVo> queryMyPageList(SysMessageBo bo, PageQuery pageQuery);

    /**
     * 标记我的某条消息为已读
     *
     * @param messageId 消息ID
     */
    void read(Long messageId);

    /**
     * 标记我的全部未读消息为已读
     */
    void readAll();

    /**
     * 新增消息通知
     *
     * @param bo 消息通知
     * @return 是否新增成功
     */
    Boolean insertByBo(SysMessageBo bo);

    /**
     * 修改消息通知
     *
     * @param bo 消息通知
     * @return 是否修改成功
     */
    Boolean updateByBo(SysMessageBo bo);

    /**
     * 校验并批量删除消息通知信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
