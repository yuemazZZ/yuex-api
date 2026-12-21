package cn.axdxa.system.mapper;

import cn.axdxa.common.mybatis.core.mapper.BaseMapperPlus;
import cn.axdxa.system.domain.SysMessage;
import cn.axdxa.system.domain.vo.SysMessageVo;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 消息通知Mapper接口
 *
 * @author axdxa
 * @date 2026-09-08
 */
public interface SysMessageMapper extends BaseMapperPlus<SysMessage, SysMessageVo> {

    /**
     * 分页查询消息通知列表（联表 sys_user 查询接收人昵称）
     *
     * @param page         分页参数
     * @param queryWrapper 查询条件
     * @return 消息通知分页列表
     */
    Page<SysMessageVo> selectMessageVoPage(@Param("page") Page<SysMessage> page, @Param(Constants.WRAPPER) Wrapper<SysMessage> queryWrapper);

    /**
     * 查询消息通知列表（联表 sys_user 查询接收人昵称）
     *
     * @param queryWrapper 查询条件
     * @return 消息通知列表
     */
    List<SysMessageVo> selectMessageVoList(@Param(Constants.WRAPPER) Wrapper<SysMessage> queryWrapper);

}
