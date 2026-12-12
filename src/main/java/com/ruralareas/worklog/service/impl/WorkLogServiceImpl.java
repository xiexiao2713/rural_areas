package com.ruralareas.worklog.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ruralareas.common.BizException;
import com.ruralareas.common.PageResult;
import com.ruralareas.entity.Tender;
import com.ruralareas.mapper.TenderMapper;
import com.ruralareas.security.CurrentUser;
import com.ruralareas.support.FileStorage;
import com.ruralareas.worklog.entity.WorkLog;
import com.ruralareas.worklog.entity.WorkLogEntry;
import com.ruralareas.worklog.mapper.WorkLogEntryMapper;
import com.ruralareas.worklog.mapper.WorkLogMapper;
import com.ruralareas.worklog.service.WorkLogService;
import com.ruralareas.worklog.support.WorkLogAttachment;
import com.ruralareas.worklog.support.WorkLogRoles;
import com.ruralareas.worklog.vo.WorkLogVos.DetailVo;
import com.ruralareas.worklog.vo.WorkLogVos.EntryVo;
import com.ruralareas.worklog.vo.WorkLogVos.ImageVo;
import com.ruralareas.worklog.vo.WorkLogVos.ListItemVo;
import com.ruralareas.worklog.vo.WorkLogVos.PermissionVo;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * 日志业务实现。
 *
 * @author AI-Generated
 */
@Service
public class WorkLogServiceImpl implements WorkLogService {

    private static final int MAX_FILES = 9;
    private static final long MAX_IMAGE_SIZE = 10L * 1024L * 1024L;

    private final WorkLogMapper mWorkLogMapper;
    private final WorkLogEntryMapper mEntryMapper;
    private final FileStorage mFileStorage;
    private final TenderMapper mTenderMapper;

    public WorkLogServiceImpl(WorkLogMapper workLogMapper, WorkLogEntryMapper entryMapper,
                              FileStorage fileStorage) {
        this(workLogMapper, entryMapper, fileStorage, null);
    }

    @Autowired
    public WorkLogServiceImpl(WorkLogMapper workLogMapper, WorkLogEntryMapper entryMapper,
                              FileStorage fileStorage, TenderMapper tenderMapper) {
        mWorkLogMapper = workLogMapper;
        mEntryMapper = entryMapper;
        mFileStorage = fileStorage;
        mTenderMapper = tenderMapper;
    }

    @Override
    public PermissionVo permissions() {
        CurrentUser.Principal user = WorkLogRoles.requireUser();
        return new PermissionVo(WorkLogRoles.submitKinds(user.roleId()), WorkLogRoles.reviewKinds(user.roleId()));
    }

    @Override
    public PageResult<ListItemVo> list(String kind, String status, Long tenderId,
                                       long pageNum, long pageSize) {
        CurrentUser.Principal user = WorkLogRoles.requireUser();
        QueryWrapper<WorkLog> wrapper = new QueryWrapper<>();
        applyVisibility(wrapper, user);
        if (kind != null && !kind.isBlank()) {
            wrapper.eq("kind", kind);
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq("status", status);
        }
        if (tenderId != null) {
            wrapper.eq("tender_id", tenderId);
        }
        wrapper.orderByDesc("last_submit_at").orderByDesc("id");
        IPage<WorkLog> page = mWorkLogMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return toPage(page, false);
    }

    @Override
    public PageResult<ListItemVo> reviewList(String kind, Long tenderId, long pageNum, long pageSize) {
        CurrentUser.Principal user = WorkLogRoles.requireUser();
        List<String> reviewKinds = WorkLogRoles.reviewKinds(user.roleId());
        if (reviewKinds.isEmpty()) {
            throw new BizException("无权审核该类型日志");
        }
        if (kind != null && !kind.isBlank() && !reviewKinds.contains(kind)) {
            throw new BizException("无权审核该类型日志");
        }
        QueryWrapper<WorkLog> wrapper = new QueryWrapper<>();
        wrapper.in("kind", reviewKinds).eq("status", WorkLogRoles.STATUS_PENDING);
        if (kind != null && !kind.isBlank()) {
            wrapper.eq("kind", kind);
        }
        if (tenderId != null) {
            wrapper.eq("tender_id", tenderId);
        }
        wrapper.orderByDesc("last_submit_at").orderByDesc("id");
        IPage<WorkLog> page = mWorkLogMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return toPage(page, true);
    }

    @Override
    public DetailVo detail(Long id) {
        WorkLog log = requireLog(id);
        checkVisible(log, WorkLogRoles.requireUser());
        List<WorkLogEntry> entries = mEntryMapper.selectList(
            new QueryWrapper<WorkLogEntry>().eq("log_id", id).orderByAsc("round"));
        Map<Long, List<ImageVo>> images = imagesByEntryIds(entries.stream().map(WorkLogEntry::getId).toList());
        List<EntryVo> vos = new ArrayList<>();
        for (WorkLogEntry entry : entries) {
            vos.add(new EntryVo(entry.getId(), entry.getRound(), entry.getContent(), entry.getStatus(),
                WorkLogRoles.format(entry.getGmtCreate()), entry.getReviewerName(), entry.getReviewComment(),
                WorkLogRoles.format(entry.getReviewedAt()), images.getOrDefault(entry.getId(), List.of())));
        }
        return new DetailVo(log.getId(), log.getKind(), log.getSerialNo(), log.getStatus(),
            log.getReporterName(), log.getTenderId(), log.getTenderName(),
            WorkLogRoles.format(log.getLastSubmitAt()), vos);
    }

    @Override
    @Transactional
    public Long submit(String content, MultipartFile[] files) {
        CurrentUser.Principal user = WorkLogRoles.requireUser();
        String kind = WorkLogRoles.requireSubmitKind(user.roleId());
        checkFiles(files);
        WorkLog log = new WorkLog();
        log.setSerialNo(nextSerial(kind, user.userId()));
        log.setKind(kind);
        log.setReporterId(user.userId());
        log.setReporterName(user.username());
        log.setRoleId(user.roleId());
        setTenderSnapshot(log, user);
        log.setStatus(WorkLogRoles.STATUS_PENDING);
        log.setCurrentEntryId(0L);
        log.setLastSubmitAt(LocalDateTime.now());
        mWorkLogMapper.insert(log);

        WorkLogEntry entry = newEntry(log.getId(), 1, content);
        mEntryMapper.insert(entry);
        attachFiles(files, entry.getId());
        log.setCurrentEntryId(entry.getId());
        mWorkLogMapper.updateById(log);
        return log.getId();
    }

    @Override
    @Transactional
    public void resubmit(Long id, String content, MultipartFile[] files) {
        WorkLog log = requireLog(id);
        CurrentUser.Principal user = WorkLogRoles.requireUser();
        if (!user.userId().equals(log.getReporterId())) {
            throw new BizException("只有上报人可以重新上报");
        }
        if (!WorkLogRoles.STATUS_REJECTED.equals(log.getStatus())) {
            throw new BizException("日志状态不允许重新上报");
        }
        if (!WorkLogRoles.submitKinds(user.roleId()).contains(log.getKind())) {
            throw new BizException("无权上报该类型日志");
        }
        checkFiles(files);

        WorkLogEntry entry = newEntry(log.getId(), nextRound(log.getId()), content);
        mEntryMapper.insert(entry);
        attachFiles(files, entry.getId());
        log.setStatus(WorkLogRoles.STATUS_PENDING);
        log.setCurrentEntryId(entry.getId());
        log.setLastSubmitAt(LocalDateTime.now());
        mWorkLogMapper.updateById(log);
    }

    @Override
    @Transactional
    public void review(Long id, String decision, String comment) {
        if (!"approve".equals(decision) && !"reject".equals(decision)) {
            throw new BizException("审核操作不合法");
        }
        WorkLog log = requireLog(id);
        CurrentUser.Principal user = WorkLogRoles.requireUser();
        WorkLogRoles.requireReviewer(user.roleId(), log.getKind());
        if (!WorkLogRoles.STATUS_PENDING.equals(log.getStatus())) {
            throw new BizException("日志状态不允许审核");
        }
        if ("reject".equals(decision) && (comment == null || comment.isBlank())) {
            throw new BizException("驳回必须填写操作意见");
        }
        WorkLogEntry entry = mEntryMapper.selectById(log.getCurrentEntryId());
        if (entry == null) {
            throw new BizException("日志不存在");
        }
        entry.setStatus("approve".equals(decision) ? WorkLogRoles.STATUS_APPROVED : WorkLogRoles.STATUS_REJECTED);
        entry.setReviewerId(user.userId());
        entry.setReviewerName(user.username());
        entry.setReviewComment(comment == null ? "" : comment.trim());
        entry.setReviewedAt(LocalDateTime.now());
        mEntryMapper.updateById(entry);
        log.setStatus(entry.getStatus());
        mWorkLogMapper.updateById(log);
    }

    private void applyVisibility(QueryWrapper<WorkLog> wrapper, CurrentUser.Principal user) {
        long roleId = user.roleId() == null ? -1L : user.roleId();
        if (roleId == WorkLogRoles.ROLE_CONSTRUCTION) {
            wrapper.eq("reporter_id", user.userId()).eq("kind", WorkLogRoles.KIND_CONSTRUCTION);
        } else if (roleId == WorkLogRoles.ROLE_SUPERVISION) {
            wrapper.and(item -> item.eq("kind", WorkLogRoles.KIND_CONSTRUCTION)
                .or()
                .eq("kind", WorkLogRoles.KIND_SUPERVISION).eq("reporter_id", user.userId()));
        } else if (roleId == WorkLogRoles.ROLE_OWNER || roleId == WorkLogRoles.ROLE_ADMIN) {
            // 与 checkVisible() 保持一致：已通过的全部可见，待审核仅本人可审核的类型可见
            List<String> reviewKinds = WorkLogRoles.reviewKinds(roleId);
            wrapper.and(item -> {
                item.eq("status", WorkLogRoles.STATUS_APPROVED);
                if (!reviewKinds.isEmpty()) {
                    item.or(nested -> nested
                        .eq("status", WorkLogRoles.STATUS_PENDING)
                        .in("kind", reviewKinds));
                }
            });
        } else {
            throw new BizException("无权查看该日志");
        }
    }

    private void checkVisible(WorkLog log, CurrentUser.Principal user) {
        long roleId = user.roleId() == null ? -1L : user.roleId();
        boolean visible;
        if (roleId == WorkLogRoles.ROLE_CONSTRUCTION) {
            visible = WorkLogRoles.KIND_CONSTRUCTION.equals(log.getKind())
                && user.userId().equals(log.getReporterId());
        } else if (roleId == WorkLogRoles.ROLE_SUPERVISION) {
            visible = WorkLogRoles.KIND_CONSTRUCTION.equals(log.getKind())
                || (WorkLogRoles.KIND_SUPERVISION.equals(log.getKind())
                    && user.userId().equals(log.getReporterId()));
        } else if (roleId == WorkLogRoles.ROLE_OWNER || roleId == WorkLogRoles.ROLE_ADMIN) {
            visible = WorkLogRoles.STATUS_APPROVED.equals(log.getStatus())
                || (WorkLogRoles.STATUS_PENDING.equals(log.getStatus())
                    && WorkLogRoles.canReview(roleId, log.getKind()));
        } else {
            visible = false;
        }
        if (!visible) {
            throw new BizException("无权查看该日志");
        }
    }

    private PageResult<ListItemVo> toPage(IPage<WorkLog> page, boolean latestEntry) {
        List<WorkLog> logs = page.getRecords();
        Map<Long, List<WorkLogEntry>> entryMap = entriesByLogIds(logs.stream().map(WorkLog::getId).toList());
        List<Long> targetIds = new ArrayList<>();
        for (WorkLog log : logs) {
            List<WorkLogEntry> rows = entryMap.get(log.getId());
            if (rows != null && !rows.isEmpty()) {
                targetIds.add(latestEntry ? rows.get(rows.size() - 1).getId() : rows.get(0).getId());
            }
        }
        Map<Long, List<ImageVo>> images = imagesByEntryIds(targetIds);
        List<ListItemVo> rows = new ArrayList<>();
        for (WorkLog log : logs) {
            List<WorkLogEntry> entries = entryMap.getOrDefault(log.getId(), List.of());
            WorkLogEntry target = entries.isEmpty() ? null
                : (latestEntry ? entries.get(entries.size() - 1) : entries.get(0));
            rows.add(toListItem(log, target, target == null ? List.of()
                : images.getOrDefault(target.getId(), List.of()), entries.size()));
        }
        return new PageResult<>(rows, page.getTotal());
    }

    private ListItemVo toListItem(WorkLog log, WorkLogEntry entry, List<ImageVo> images, int entryCount) {
        return new ListItemVo(log.getId(), log.getKind(), log.getSerialNo(), log.getStatus(),
            entry == null ? "" : entry.getContent(), log.getReporterName(), log.getTenderId(),
            log.getTenderName(),
            WorkLogRoles.format(log.getLastSubmitAt()), entry == null ? "" : WorkLogRoles.format(entry.getReviewedAt()),
            entry == null ? "" : entry.getReviewComment(), entryCount, images);
    }

    private Map<Long, List<WorkLogEntry>> entriesByLogIds(List<Long> logIds) {
        Map<Long, List<WorkLogEntry>> result = new HashMap<>();
        if (logIds.isEmpty()) {
            return result;
        }
        List<WorkLogEntry> rows = mEntryMapper.selectList(new QueryWrapper<WorkLogEntry>().in("log_id", logIds));
        for (WorkLogEntry row : rows) {
            result.computeIfAbsent(row.getLogId(), key -> new ArrayList<>()).add(row);
        }
        result.values().forEach(list -> list.sort(Comparator.comparingInt(WorkLogEntry::getRound)));
        return result;
    }

    private Map<Long, List<ImageVo>> imagesByEntryIds(List<Long> entryIds) {
        Map<Long, List<String>> names = mFileStorage.fileNamesByBusinessIds(WorkLogAttachment.BIZ_TYPE, entryIds);
        Map<Long, List<ImageVo>> result = new HashMap<>();
        names.forEach((id, list) -> result.put(id, list.stream().map(this::imageVo).toList()));
        return result;
    }

    private ImageVo imageVo(String fileName) {
        String url = "/file/download?fileName=" + URLEncoder.encode(fileName, StandardCharsets.UTF_8);
        return new ImageVo(fileName, url);
    }

    private void checkFiles(MultipartFile[] files) {
        if (files == null || files.length == 0) {
            return;
        }
        if (files.length > MAX_FILES) {
            throw new BizException("最多上传 9 张图片");
        }
        for (MultipartFile file : files) {
            String type = file.getContentType();
            if (type == null || !type.startsWith("image/")) {
                throw new BizException("只能上传图片文件");
            }
            if (file.getSize() > MAX_IMAGE_SIZE) {
                throw new BizException("单张图片不能超过 10 MB");
            }
        }
    }

    private void attachFiles(MultipartFile[] files, Long entryId) {
        if (files == null) {
            return;
        }
        for (MultipartFile file : files) {
            mFileStorage.attach(file, WorkLogAttachment.BIZ_TYPE, entryId);
        }
    }

    private WorkLogEntry newEntry(Long logId, Integer round, String content) {
        WorkLogEntry entry = new WorkLogEntry();
        entry.setLogId(logId);
        entry.setRound(round);
        entry.setContent(content.trim());
        entry.setStatus(WorkLogRoles.STATUS_PENDING);
        return entry;
    }

    private void setTenderSnapshot(WorkLog log, CurrentUser.Principal user) {
        if (user.tenderId() == null || mTenderMapper == null) {
            throw new BizException("操作人未绑定标段");
        }
        Tender tender = mTenderMapper.selectById(user.tenderId());
        if (tender == null) {
            throw new BizException("操作人所在标段不存在");
        }
        log.setTenderId(tender.getId());
        log.setTenderName(tender.getTenderName());
    }

    private int nextSerial(String kind, Long reporterId) {
        WorkLog last = mWorkLogMapper.selectOne(new QueryWrapper<WorkLog>()
            .eq("kind", kind).eq("reporter_id", reporterId).orderByDesc("serial_no").last("LIMIT 1"));
        return last == null || last.getSerialNo() == null ? 1 : last.getSerialNo() + 1;
    }

    private int nextRound(Long logId) {
        WorkLogEntry last = mEntryMapper.selectOne(new QueryWrapper<WorkLogEntry>()
            .eq("log_id", logId).orderByDesc("round").last("LIMIT 1"));
        return last == null || last.getRound() == null ? 1 : last.getRound() + 1;
    }

    private WorkLog requireLog(Long id) {
        if (id == null) {
            throw new BizException("日志不存在");
        }
        WorkLog log = mWorkLogMapper.selectById(id);
        if (log == null) {
            throw new BizException("日志不存在");
        }
        return log;
    }
}
