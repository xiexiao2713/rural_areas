package com.ruralareas.worklog.service;

import com.ruralareas.common.PageResult;
import com.ruralareas.worklog.vo.WorkLogVos.DetailVo;
import com.ruralareas.worklog.vo.WorkLogVos.ListItemVo;
import com.ruralareas.worklog.vo.WorkLogVos.PermissionVo;
import org.springframework.web.multipart.MultipartFile;

/**
 * 日志业务接口。
 *
 * @author AI-Generated
 */
public interface WorkLogService {

    /**
     * 当前用户权限。
     *
     * @return 权限
     */
    PermissionVo permissions();

    /**
     * 分页列表。
     *
     * @param kind 日志类型
     * @param status 状态
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    PageResult<ListItemVo> list(String kind, String status, Long tenderId, long pageNum, long pageSize);

    /**
     * 待我审核列表。
     *
     * @param kind 日志类型
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    PageResult<ListItemVo> reviewList(String kind, Long tenderId, long pageNum, long pageSize);

    /**
     * 日志详情。
     *
     * @param id 日志 id
     * @return 详情
     */
    DetailVo detail(Long id);

    /**
     * 上报日志。
     *
     * @param content 内容
     * @param files 图片
     * @return 日志 id
     */
    Long submit(String content, MultipartFile[] files);

    /**
     * 驳回后重新上报。
     *
     * @param id 日志 id
     * @param content 内容
     * @param files 图片
     */
    void resubmit(Long id, String content, MultipartFile[] files);

    /**
     * 审核日志。
     *
     * @param id 日志 id
     * @param decision approve 或 reject
     * @param comment 操作意见
     */
    void review(Long id, String decision, String comment);
}
