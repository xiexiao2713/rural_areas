package com.ruralareas.supervisornotice.vo;

import java.util.List;

/**
 * 通知单响应结构。
 *
 * @author AI-Generated
 */
public final class SupervisorNoticeVos {

    private SupervisorNoticeVos() {
    }

    /**
     * 权限。
     *
     * @param canIssue 是否可发起
     * @param canReply 是否可回复
     * @param canReview 是否可审核
     */
    public record PermissionVo(boolean canIssue, boolean canReply, boolean canReview) {
    }

    /**
     * 附件。
     *
     * @param fileName 下载文件名
     * @param url 下载地址
     */
    public record ImageVo(String fileName, String url) {
    }

    /**
     * 列表行。
     *
     * @param id 通知单 id
     * @param serialNo 序号
     * @param title 通知事项
     * @param status 状态
     * @param content 首轮通知内容
     * @param issuerName 发起人
     * @param submitTime 最近一次提交时间
     * @param reviewedAt 审核时间
     * @param reviewComment 操作意见
     * @param entryCount 轮次数量
     * @param imageList 首轮附件
     */
    public record ListItemVo(Long id, Integer serialNo, String title, String status, String content,
                             String issuerName, Long tenderId, String tenderName, String submitTime, String reviewedAt,
                             String reviewComment, Integer entryCount, List<ImageVo> imageList) {
    }

    /**
     * 详情中的一轮。
     *
     * @param id 轮次 id
     * @param round 轮次
     * @param phase issue 发起 / reply 回复
     * @param content 内容
     * @param status 本轮状态
     * @param submitTime 提交时间
     * @param userName 提交人
     * @param reviewerName 审核人
     * @param reviewComment 操作意见
     * @param reviewedAt 审核时间
     * @param images 附件
     */
    public record EntryVo(Long id, Integer round, String phase, String content, String status,
                          String submitTime, String userName, String reviewerName, String reviewComment,
                          String reviewedAt, List<ImageVo> images) {
    }

    /**
     * 详情。
     *
     * @param id 通知单 id
     * @param serialNo 序号
     * @param title 通知事项
     * @param status 状态
     * @param issuerName 发起人
     * @param submitTime 最近一次提交时间
     * @param entries 全部轮次
     */
    public record DetailVo(Long id, Integer serialNo, String title, String status, String issuerName,
                           Long tenderId, String tenderName, String submitTime, List<EntryVo> entries) {
    }
}
