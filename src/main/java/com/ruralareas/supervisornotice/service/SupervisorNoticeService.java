package com.ruralareas.supervisornotice.service;

import com.ruralareas.common.PageResult;
import com.ruralareas.supervisornotice.vo.SupervisorNoticeVos.DetailVo;
import com.ruralareas.supervisornotice.vo.SupervisorNoticeVos.ListItemVo;
import com.ruralareas.supervisornotice.vo.SupervisorNoticeVos.PermissionVo;
import org.springframework.web.multipart.MultipartFile;

/**
 * 通知单业务接口。
 *
 * @author AI-Generated
 */
public interface SupervisorNoticeService {

    /**
     * 取当前用户权限。
     *
     * @return 权限
     */
    PermissionVo permissions();

    /**
     * 取通知单列表。
     *
     * @param status 状态
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    PageResult<ListItemVo> list(String status, Long tenderId, long pageNum, long pageSize);

    /**
     * 取待我审核列表。
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    PageResult<ListItemVo> reviewList(Long tenderId, long pageNum, long pageSize);

    /**
     * 取通知单详情。
     *
     * @param id 通知单 id
     * @return 详情
     */
    DetailVo detail(Long id);

    /**
     * 监理发起通知单。
     *
     * @param title 通知事项
     * @param content 通知内容
     * @param files 图片
     * @return 通知单 id
     */
    Long issue(String title, String content, MultipartFile[] files);

    /**
     * 施工单位回复。
     *
     * @param id 通知单 id
     * @param content 回复内容
     * @param files 图片
     */
    void reply(Long id, String content, MultipartFile[] files);

    /**
     * 驳回后重新回复。
     *
     * @param id 通知单 id
     * @param content 回复内容
     * @param files 图片
     */
    void resubmit(Long id, String content, MultipartFile[] files);

    /**
     * 审核回复。
     *
     * @param id 通知单 id
     * @param decision approve 或 reject
     * @param comment 操作意见
     */
    void review(Long id, String decision, String comment);
}
