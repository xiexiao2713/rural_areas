package com.ruralareas.supervisornotice.controller;

import com.ruralareas.common.ApiResult;
import com.ruralareas.supervisornotice.dto.SupervisorNoticeDtos.IssueRequest;
import com.ruralareas.supervisornotice.dto.SupervisorNoticeDtos.ReplyRequest;
import com.ruralareas.supervisornotice.dto.SupervisorNoticeDtos.ReviewRequest;
import com.ruralareas.supervisornotice.service.SupervisorNoticeService;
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
 * 监理通知单接口。
 *
 * @author AI-Generated
 */
@RestController
@RequestMapping("/api/supervisorNotice")
public class SupervisorNoticeController {

    private final SupervisorNoticeService mNoticeService;

    public SupervisorNoticeController(SupervisorNoticeService noticeService) {
        mNoticeService = noticeService;
    }

    /**
     * 当前用户权限。
     *
     * @return 权限
     */
    @GetMapping("/permissions")
    public ApiResult<?> permissions() {
        return ApiResult.ok(mNoticeService.permissions());
    }

    /**
     * 通知单列表。
     *
     * @param status 状态
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    @GetMapping("/list")
    public ApiResult<?> list(@RequestParam(required = false) String status,
                             @RequestParam(required = false) Long tenderId,
                             @RequestParam(defaultValue = "1") int pageNum,
                             @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResult.ok(mNoticeService.list(status, tenderId,
            Math.max(1, pageNum), Math.min(100, Math.max(1, pageSize))));
    }

    /**
     * 待我审核列表。
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    @GetMapping("/reviewList")
    public ApiResult<?> reviewList(@RequestParam(defaultValue = "1") int pageNum,
                                   @RequestParam(required = false) Long tenderId,
                                   @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResult.ok(mNoticeService.reviewList(tenderId,
            Math.max(1, pageNum), Math.min(100, Math.max(1, pageSize))));
    }

    /**
     * 通知单详情。
     *
     * @param id 通知单 id
     * @return 详情
     */
    @GetMapping("/detail")
    public ApiResult<?> detail(@RequestParam Long id) {
        return ApiResult.ok(mNoticeService.detail(id));
    }

    /**
     * 监理发起通知单。
     *
     * @param request 事项与内容
     * @param files 图片
     * @return 通知单 id
     */
    @PostMapping("/issue")
    public ApiResult<?> issue(@Valid @ModelAttribute IssueRequest request,
                              @RequestParam(value = "files", required = false) MultipartFile[] files) {
        return ApiResult.ok(mNoticeService.issue(request.title(), request.content(), files));
    }

    /**
     * 施工单位回复。
     *
     * @param request 通知单 id 与回复内容
     * @param files 图片
     * @return 空响应
     */
    @PostMapping("/reply")
    public ApiResult<?> reply(@Valid @ModelAttribute ReplyRequest request,
                              @RequestParam(value = "files", required = false) MultipartFile[] files) {
        mNoticeService.reply(request.id(), request.content(), files);
        return ApiResult.ok();
    }

    /**
     * 驳回后重新回复。
     *
     * @param request 通知单 id 与回复内容
     * @param files 图片
     * @return 空响应
     */
    @PostMapping("/resubmit")
    public ApiResult<?> resubmit(@Valid @ModelAttribute ReplyRequest request,
                                 @RequestParam(value = "files", required = false) MultipartFile[] files) {
        mNoticeService.resubmit(request.id(), request.content(), files);
        return ApiResult.ok();
    }

    /**
     * 审核回复。
     *
     * @param request 审核参数
     * @return 空响应
     */
    @PostMapping("/review")
    public ApiResult<?> review(@Valid @RequestBody ReviewRequest request) {
        mNoticeService.review(request.id(), request.decision(), request.comment());
        return ApiResult.ok();
    }
}
