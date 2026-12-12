package com.ruralareas.worklog.controller;

import com.ruralareas.common.ApiResult;
import com.ruralareas.worklog.dto.WorkLogDtos.ResubmitRequest;
import com.ruralareas.worklog.dto.WorkLogDtos.ReviewRequest;
import com.ruralareas.worklog.dto.WorkLogDtos.SubmitRequest;
import com.ruralareas.worklog.service.WorkLogService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 施工日志 / 监理日志接口。
 *
 * @author AI-Generated
 */
@RestController
@RequestMapping("/api/worklog")
public class WorkLogController {

    private final WorkLogService mWorkLogService;

    public WorkLogController(WorkLogService workLogService) {
        mWorkLogService = workLogService;
    }

    /**
     * 当前用户权限。
     *
     * @return 权限
     */
    @GetMapping("/permissions")
    public ApiResult<?> permissions() {
        return ApiResult.ok(mWorkLogService.permissions());
    }

    /**
     * 日志列表。
     *
     * @param kind 日志类型
     * @param status 状态
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    @GetMapping("/list")
    public ApiResult<?> list(@RequestParam(required = false) String kind,
                             @RequestParam(required = false) String status,
                             @RequestParam(required = false) Long tenderId,
                             @RequestParam(defaultValue = "1") int pageNum,
                             @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResult.ok(mWorkLogService.list(kind, status, tenderId,
            Math.max(1, pageNum), Math.min(100, Math.max(1, pageSize))));
    }

    /**
     * 待我审核列表。
     *
     * @param kind 日志类型
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    @GetMapping("/reviewList")
    public ApiResult<?> reviewList(@RequestParam(required = false) String kind,
                                   @RequestParam(required = false) Long tenderId,
                                   @RequestParam(defaultValue = "1") int pageNum,
                                   @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResult.ok(mWorkLogService.reviewList(kind, tenderId,
            Math.max(1, pageNum), Math.min(100, Math.max(1, pageSize))));
    }

    /**
     * 日志详情。
     *
     * @param id 日志 id
     * @return 详情
     */
    @GetMapping("/detail")
    public ApiResult<?> detail(@RequestParam Long id) {
        return ApiResult.ok(mWorkLogService.detail(id));
    }

    /**
     * 上报日志。
     *
     * @param request 内容
     * @param files 图片
     * @return 日志 id
     */
    @PostMapping("/submit")
    public ApiResult<?> submit(@Valid @ModelAttribute SubmitRequest request,
                               @RequestParam(value = "files", required = false) MultipartFile[] files) {
        return ApiResult.ok(mWorkLogService.submit(request.content(), files));
    }

    /**
     * 驳回后重新上报。
     *
     * @param request 日志 id 与内容
     * @param files 图片
     * @return 空响应
     */
    @PostMapping("/resubmit")
    public ApiResult<?> resubmit(@Valid @ModelAttribute ResubmitRequest request,
                                 @RequestParam(value = "files", required = false) MultipartFile[] files) {
        mWorkLogService.resubmit(request.id(), request.content(), files);
        return ApiResult.ok();
    }

    /**
     * 审核日志。
     *
     * @param request 审核参数
     * @return 空响应
     */
    @PostMapping("/review")
    public ApiResult<?> review(@Valid @RequestBody ReviewRequest request) {
        mWorkLogService.review(request.id(), request.decision(), request.comment());
        return ApiResult.ok();
    }
}
