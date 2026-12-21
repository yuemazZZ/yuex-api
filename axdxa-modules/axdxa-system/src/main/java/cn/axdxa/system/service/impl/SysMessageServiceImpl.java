package cn.axdxa.system.service.impl;

import cn.axdxa.common.core.constant.SystemConstants;
import cn.axdxa.common.core.enums.MessageReadFlag;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.MapstructUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.satoken.utils.LoginHelper;
import cn.axdxa.system.domain.SysMessage;
import cn.axdxa.system.domain.bo.SysMessageBo;
import cn.axdxa.system.domain.vo.SysMessageVo;
import cn.axdxa.system.mapper.SysMessageMapper;
import cn.axdxa.system.service.ISysMessageService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * 消息通知Service业务层处理
 *
 * @author axdxa
 * @date 2026-09-08
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SysMessageServiceImpl implements ISysMessageService {

    private final SysMessageMapper baseMapper;

    /**
     * 查询消息通知
     *
     * @param messageId 主键
     * @return 消息通知
     */
    @Override
    public SysMessageVo queryById(Long messageId){
        return baseMapper.selectVoById(messageId);
    }

    /**
     * 分页查询消息通知列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 消息通知分页列表
     */
    @Override
    public TableDataInfo<SysMessageVo> queryPageList(SysMessageBo bo, PageQuery pageQuery) {
        QueryWrapper<SysMessage> qw = buildQueryWrapper(bo);
        Page<SysMessageVo> result = baseMapper.selectMessageVoPage(pageQuery.build(), qw);
        return TableDataInfo.build(result);
    }

    /**
     * 查询符合条件的消息通知列表
     *
     * @param bo 查询条件
     * @return 消息通知列表
     */
    @Override
    public List<SysMessageVo> queryList(SysMessageBo bo) {
        QueryWrapper<SysMessage> qw = buildQueryWrapper(bo);
        return baseMapper.selectMessageVoList(qw);
    }

    /**
     * 分页查询我的消息（仅当前登录人，按接收时间倒序）
     *
     * <p>不复用 {@link #queryPageList}：那条查询联表 sys_user 是为了按接收人昵称搜<b>别人</b>的消息，
     * 我的消息接收人恒为自己，不需要联表；排序也相反 —— 管理端按 message_id 升序，
     * 这里倒序，首页只取前几条时拿到的才是最新消息。</p>
     *
     * @param bo        查询条件（readFlag 不传则查全部）
     * @param pageQuery 分页参数
     * @return 我的消息分页列表
     */
    @Override
    public TableDataInfo<SysMessageVo> queryMyPageList(SysMessageBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<SysMessage> lqw = Wrappers.lambdaQuery();
        // 仅本人：接收人恒取自登录态，不接受入参传入（传了也不认，防越权查他人消息）
        lqw.eq(SysMessage::getReceiveUserId, LoginHelper.getUserId())
            .eq(StringUtils.isNotBlank(bo.getReadFlag()), SysMessage::getReadFlag, bo.getReadFlag())
            .eq(StringUtils.isNotBlank(bo.getBusinessType()), SysMessage::getBusinessType, bo.getBusinessType())
            .like(StringUtils.isNotBlank(bo.getTitle()), SysMessage::getTitle, bo.getTitle())
            .orderByDesc(SysMessage::getCreateTime);
        Page<SysMessageVo> result = baseMapper.selectVoPage(pageQuery.build(), lqw);
        return TableDataInfo.build(result);
    }

    /**
     * 标记我的某条消息为已读
     *
     * <p>只认本人的消息：他人的消息按「不存在」处理（不区分「不存在」与「不是你的」，避免探测他人数据）。
     * 已读的不再重复写阅读时间，重复点击 / 前端重试都静默成功 —— 接口幂等，不会返回「操作失败」。</p>
     *
     * @param messageId 消息ID
     */
    @Override
    public void read(Long messageId) {
        SysMessage message = baseMapper.selectById(messageId);
        if (message == null || !Objects.equals(message.getReceiveUserId(), LoginHelper.getUserId())) {
            throw new ServiceException("消息不存在");
        }
        if (MessageReadFlag.READ.getCode().equals(message.getReadFlag())) {
            return;
        }
        SysMessage update = new SysMessage();
        update.setMessageId(messageId);
        update.setReadFlag(MessageReadFlag.READ.getCode());
        update.setReadTime(new Date());
        baseMapper.updateById(update);
    }

    /**
     * 标记我的全部未读消息为已读
     *
     * <p>只动本人的未读：他人的消息、已读的消息都不碰，没有未读时也不报错（幂等）。</p>
     */
    @Override
    public void readAll() {
        baseMapper.update(null, Wrappers.<SysMessage>lambdaUpdate()
            .set(SysMessage::getReadFlag, MessageReadFlag.READ.getCode())
            .set(SysMessage::getReadTime, new Date())
            // 走 Wrapper 更新不会触发审计字段自动填充，这里手动补上更新时间与更新人
            .set(SysMessage::getUpdateTime, new Date())
            .set(SysMessage::getUpdateBy, LoginHelper.getUserId())
            .eq(SysMessage::getReceiveUserId, LoginHelper.getUserId())
            .eq(SysMessage::getReadFlag, MessageReadFlag.UNREAD.getCode()));
    }

    /**
     * 构建查询条件（联表 sys_user，接收人按昵称模糊搜索）
     */
    private QueryWrapper<SysMessage> buildQueryWrapper(SysMessageBo bo) {
        QueryWrapper<SysMessage> qw = Wrappers.query();
        qw.eq("m.del_flag", SystemConstants.NORMAL)
            .like(StringUtils.isNotBlank(bo.getReceiveNickName()), "u.nick_name", bo.getReceiveNickName())
            .eq(StringUtils.isNotBlank(bo.getBusinessType()), "m.business_type", bo.getBusinessType())
            .like(StringUtils.isNotBlank(bo.getTitle()), "m.title", bo.getTitle())
            .eq(StringUtils.isNotBlank(bo.getReadFlag()), "m.read_flag", bo.getReadFlag())
            .orderByAsc("m.message_id");
        return qw;
    }

    /**
     * 新增消息通知
     *
     * @param bo 消息通知
     * @return 是否新增成功
     */
    @Override
    public Boolean insertByBo(SysMessageBo bo) {
        SysMessage add = MapstructUtils.convert(bo, SysMessage.class);
        validEntityBeforeSave(add);
        boolean flag = baseMapper.insert(add) > 0;
        if (flag) {
            bo.setMessageId(add.getMessageId());
        }
        return flag;
    }

    /**
     * 修改消息通知
     *
     * @param bo 消息通知
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(SysMessageBo bo) {
        SysMessage update = MapstructUtils.convert(bo, SysMessage.class);
        validEntityBeforeSave(update);
        return baseMapper.updateById(update) > 0;
    }

    /**
     * 保存前的数据校验
     */
    private void validEntityBeforeSave(SysMessage entity){
        //TODO 做一些数据校验,如唯一约束
    }

    /**
     * 校验并批量删除消息通知信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if(isValid){
            //TODO 做一些业务上的校验,判断是否需要校验
        }
        return baseMapper.deleteByIds(ids) > 0;
    }
}
