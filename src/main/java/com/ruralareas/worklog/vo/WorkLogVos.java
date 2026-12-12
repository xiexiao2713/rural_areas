package com.ruralareas.worklog.vo;

import java.util.List;

/**
 * 日志模块响应结构。
 *
 * @author AI-Generated
 */
public final class WorkLogVos {

    private WorkLogVos() {
    }

    /**
     * 权限。
     *
     * @param canSubmit 可上报类型
     * @param canReview 可审核类型
     */
    public record PermissionVo(List<String> canSubmit, List<String> canReview) {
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
     * @param id 日志 id
     * @param kind 日志类型
     * @param serialNo 序号
     * @param status 状态
     * @param content 首轮内容
     * @param reporterName 上报人
     * @param submitTime 最近上报时间
     * @param reviewedAt 审核时间
     * @param reviewComment 操作意见
     * @param entryCount 上报轮次
     * @param imageList 首轮附件
     */
    public record ListItemVo(Long id, String kind, Integer serialNo, String status, String content,
                             String reporterName, Long tenderId, String tenderName, String submitTime, String reviewedAt,
                             String reviewComment, Integer entryCount, List<ImageVo> imageList) {
    }

    /**
     * 详情中的一轮上报。
     *
     * @param id 版本 id
     * @param round 轮次
     * @param content 内容
     * @param status 状态
     * @param submitTime 上报时间
     * @param reviewerName 审核人
     * @param reviewComment 操作意见
     * @param reviewedAt 审核时间
     * @param images 附件
     */
    public record EntryVo(Long id, Integer round, String content, String status, String submitTime,
                          String reviewerName, String reviewComment, String reviewedAt,
                          List<ImageVo> images) {
    }

    /**
     * 详情。
     *
     * @param id 日志 id
     * @param kind 日志类型
     * @param serialNo 序号
     * @param status 状态
     * @param reporterName 上报人
     * @param submitTime 最近上报时间
     * @param entries 全部上报轮次
     */
    public record DetailVo(Long id, String kind, Integer serialNo, String status, String reporterName,
                           Long tenderId, String tenderName, String submitTime, List<EntryVo> entries) {
    }
}
