package com.ruralareas.supervisornotice.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ruralareas.common.BizException;
import com.ruralareas.common.PageResult;
import com.ruralareas.entity.Tender;
import com.ruralareas.mapper.TenderMapper;
import com.ruralareas.security.CurrentUser;
import com.ruralareas.support.FileStorage;
import com.ruralareas.supervisornotice.entity.SupervisorNotice;
import com.ruralareas.supervisornotice.entity.SupervisorNoticeEntry;
import com.ruralareas.supervisornotice.mapper.SupervisorNoticeEntryMapper;
import com.ruralareas.supervisornotice.mapper.SupervisorNoticeMapper;
import com.ruralareas.supervisornotice.service.SupervisorNoticeService;
import com.ruralareas.supervisornotice.support.NoticeAttachment;
import com.ruralareas.supervisornotice.support.NoticeRoles;
import com.ruralareas.supervisornotice.vo.SupervisorNoticeVos.DetailVo;
import com.ruralareas.supervisornotice.vo.SupervisorNoticeVos.EntryVo;
import com.ruralareas.supervisornotice.vo.SupervisorNoticeVos.ImageVo;
import com.ruralareas.supervisornotice.vo.SupervisorNoticeVos.ListItemVo;
import com.ruralareas.supervisornotice.vo.SupervisorNoticeVos.PermissionVo;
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
 * 通知单业务实现。
 *
 * @author AI-Generated
 */
@Service
public class SupervisorNoticeServiceImpl implements SupervisorNoticeService {

    private static final int MAX_FILES = 9;
    private static final long MAX_IMAGE_SIZE = 10L * 1024L * 1024L;

    private final SupervisorNoticeMapper mNoticeMapper;
    private final SupervisorNoticeEntryMapper mEntryMapper;
    private final FileStorage mFileStorage;
    private final TenderMapper mTenderMapper;

    public SupervisorNoticeServiceImpl(SupervisorNoticeMapper noticeMapper,
                                       SupervisorNoticeEntryMapper entryMapper,
                                       FileStorage fileStorage) {
        this(noticeMapper, entryMapper, fileStorage, null);
    }

    @Autowired
    public SupervisorNoticeServiceImpl(SupervisorNoticeMapper noticeMapper,
                                       SupervisorNoticeEntryMapper entryMapper,
                                       FileStorage fileStorage, TenderMapper tenderMapper) {
        mNoticeMapper = noticeMapper;
        mEntryMapper = entryMapper;
        mFileStorage = fileStorage;
        mTenderMapper = tenderMapper;
    }

    @Override
    public PermissionVo permissions() {
        CurrentUser.Principal user = NoticeRoles.requireUser();
        Long roleId = user.roleId();
        return new PermissionVo(NoticeRoles.canIssue(roleId), NoticeRoles.canReply(roleId),
            NoticeRoles.canReview(roleId));
    }

    @Override
    public PageResult<ListItemVo> list(String status, Long tenderId, long pageNum, long pageSize) {
        CurrentUser.Principal user = NoticeRoles.requireUser();
        QueryWrapper<SupervisorNotice> wrapper = new QueryWrapper<>();
        applyVisibility(wrapper, user.roleId());
        if (status != null && !status.isBlank()) {
            wrapper.eq("status", status);
        }
        if (tenderId != null) {
            wrapper.eq("tender_id", tenderId);
        }
        wrapper.orderByDesc("last_submit_at").orderByDesc("id");
        return toPage(mNoticeMapper.selectPage(new Page<>(pageNum, pageSize), wrapper), false);
    }

    @Override
    public PageResult<ListItemVo> reviewList(Long tenderId, long pageNum, long pageSize) {
        NoticeRoles.requireReviewer(NoticeRoles.requireUser().roleId());
        QueryWrapper<SupervisorNotice> wrapper = new QueryWrapper<>();
        wrapper.eq("status", NoticeRoles.STATUS_REPLIED);
        if (tenderId != null) {
            wrapper.eq("tender_id", tenderId);
        }
        wrapper.orderByDesc("last_submit_at").orderByDesc("id");
        return toPage(mNoticeMapper.selectPage(new Page<>(pageNum, pageSize), wrapper), true);
    }

    @Override
    public DetailVo detail(Long id) {
        SupervisorNotice notice = requireNotice(id);
        checkVisible(notice, NoticeRoles.requireUser().roleId());
        List<SupervisorNoticeEntry> entries = mEntryMapper.selectList(new QueryWrapper<SupervisorNoticeEntry>()
            .eq("notice_id", id).orderByAsc("round"));
        Map<Long, List<ImageVo>> images = imagesByEntryIds(entries.stream()
            .map(SupervisorNoticeEntry::getId).toList());
        List<EntryVo> vos = new ArrayList<>();
        for (SupervisorNoticeEntry entry : entries) {
            vos.add(toEntryVo(entry, images.getOrDefault(entry.getId(), List.of())));
        }
        return new DetailVo(notice.getId(), notice.getSerialNo(), notice.getTitle(), notice.getStatus(),
            notice.getIssuerName(), notice.getTenderId(), notice.getTenderName(),
            NoticeRoles.format(notice.getLastSubmitAt()), vos);
    }

    @Override
    @Transactional
    public Long issue(String title, String content, MultipartFile[] files) {
        CurrentUser.Principal user = NoticeRoles.requireUser();
        NoticeRoles.requireIssuer(user.roleId());
        checkFiles(files);
        SupervisorNotice notice = new SupervisorNotice();
        notice.setSerialNo(nextSerial(user.userId()));
        notice.setTitle(title.trim());
        notice.setIssuerId(user.userId());
        notice.setIssuerName(user.username());
        notice.setRoleId(user.roleId());
        setTenderSnapshot(notice, user);
        notice.setStatus(NoticeRoles.STATUS_PENDING);
        notice.setCurrentEntryId(0L);
        notice.setLastSubmitAt(LocalDateTime.now());
        mNoticeMapper.insert(notice);

        SupervisorNoticeEntry entry = newEntry(notice.getId(), 1, NoticeRoles.PHASE_ISSUE,
            content, user);
        mEntryMapper.insert(entry);
        attachFiles(files, entry.getId());
        notice.setCurrentEntryId(entry.getId());
        mNoticeMapper.updateById(notice);
        return notice.getId();
    }

    @Override
    @Transactional
    public void reply(Long id, String content, MultipartFile[] files) {
        CurrentUser.Principal user = NoticeRoles.requireUser();
        NoticeRoles.requireReplier(user.roleId());
        SupervisorNotice notice = requireNotice(id);
        if (!NoticeRoles.STATUS_PENDING.equals(notice.getStatus())) {
            throw new BizException("通知单状态不允许回复");
        }
        addReply(notice, content, files, user);
    }

    @Override
    @Transactional
    public void resubmit(Long id, String content, MultipartFile[] files) {
        CurrentUser.Principal user = NoticeRoles.requireUser();
        NoticeRoles.requireReplier(user.roleId());
        SupervisorNotice notice = requireNotice(id);
        if (!NoticeRoles.STATUS_REJECTED.equals(notice.getStatus())) {
            throw new BizException("通知单状态不允许重新回复");
        }
        SupervisorNoticeEntry latest = requireEntry(notice.getCurrentEntryId());
        if (!user.userId().equals(latest.getUserId())) {
            throw new BizException("只有原回复人可以重新回复");
        }
        addReply(notice, content, files, user);
    }

    @Override
    @Transactional
    public void review(Long id, String decision, String comment) {
        NoticeRoles.requireReviewer(NoticeRoles.requireUser().roleId());
        if (!"approve".equals(decision) && !"reject".equals(decision)) {
            throw new BizException("审核操作不合法");
        }
        SupervisorNotice notice = requireNotice(id);
        if (!NoticeRoles.STATUS_REPLIED.equals(notice.getStatus())) {
            throw new BizException("通知单状态不允许审核");
        }
        if ("reject".equals(decision) && (comment == null || comment.isBlank())) {
            throw new BizException("驳回必须填写操作意见");
        }
        CurrentUser.Principal user = NoticeRoles.requireUser();
        SupervisorNoticeEntry entry = requireEntry(notice.getCurrentEntryId());
        entry.setStatus("approve".equals(decision) ? NoticeRoles.STATUS_APPROVED : NoticeRoles.STATUS_REJECTED);
        entry.setReviewerId(user.userId());
        entry.setReviewerName(user.username());
        entry.setReviewComment(comment == null ? "" : comment.trim());
        entry.setReviewedAt(LocalDateTime.now());
        mEntryMapper.updateById(entry);
        notice.setStatus(entry.getStatus());
        mNoticeMapper.updateById(notice);
    }

    private void addReply(SupervisorNotice notice, String content, MultipartFile[] files,
                          CurrentUser.Principal user) {
        checkFiles(files);
        SupervisorNoticeEntry entry = newEntry(notice.getId(), nextRound(notice.getId()),
            NoticeRoles.PHASE_REPLY, content, user);
        entry.setStatus(NoticeRoles.STATUS_REPLIED);
        mEntryMapper.insert(entry);
        attachFiles(files, entry.getId());
        notice.setStatus(NoticeRoles.STATUS_REPLIED);
        notice.setCurrentEntryId(entry.getId());
        notice.setLastSubmitAt(LocalDateTime.now());
        mNoticeMapper.updateById(notice);
    }

    private void applyVisibility(QueryWrapper<SupervisorNotice> wrapper, Long roleId) {
        List<String> statuses = NoticeRoles.visibleStatuses(roleId);
        if (statuses != null) {
            wrapper.in("status", statuses);
        }
    }

    private void checkVisible(SupervisorNotice notice, Long roleId) {
        List<String> statuses = NoticeRoles.visibleStatuses(roleId);
        if (statuses != null && !statuses.contains(notice.getStatus())) {
            throw new BizException("无权查看该通知单");
        }
    }

    private PageResult<ListItemVo> toPage(IPage<SupervisorNotice> page, boolean latestEntry) {
        List<SupervisorNotice> notices = page.getRecords();
        Map<Long, List<SupervisorNoticeEntry>> entryMap = entriesByNoticeIds(notices.stream()
            .map(SupervisorNotice::getId).toList());
        List<Long> targetIds = new ArrayList<>();
        for (SupervisorNotice notice : notices) {
            List<SupervisorNoticeEntry> rows = entryMap.get(notice.getId());
            if (rows != null && !rows.isEmpty()) {
                targetIds.add(latestEntry ? rows.get(rows.size() - 1).getId() : rows.get(0).getId());
            }
        }
        Map<Long, List<ImageVo>> images = imagesByEntryIds(targetIds);
        List<ListItemVo> rows = new ArrayList<>();
        for (SupervisorNotice notice : notices) {
            rows.add(toListItem(notice, entryMap.getOrDefault(notice.getId(), List.of()), images, latestEntry));
        }
        return new PageResult<>(rows, page.getTotal());
    }

    private ListItemVo toListItem(SupervisorNotice notice, List<SupervisorNoticeEntry> entries,
                                  Map<Long, List<ImageVo>> images, boolean latestEntry) {
        SupervisorNoticeEntry first = entries.isEmpty() ? null : entries.get(0);
        SupervisorNoticeEntry latest = entries.isEmpty() ? null : entries.get(entries.size() - 1);
        SupervisorNoticeEntry target = latestEntry ? latest : first;
        return new ListItemVo(notice.getId(), notice.getSerialNo(), notice.getTitle(), notice.getStatus(),
            target == null ? "" : target.getContent(), notice.getIssuerName(), notice.getTenderId(),
            notice.getTenderName(),
            NoticeRoles.format(notice.getLastSubmitAt()), latest == null ? "" : NoticeRoles.format(latest.getReviewedAt()),
            latest == null ? "" : latest.getReviewComment(), entries.size(),
            target == null ? List.of() : images.getOrDefault(target.getId(), List.of()));
    }

    private EntryVo toEntryVo(SupervisorNoticeEntry entry, List<ImageVo> images) {
        return new EntryVo(entry.getId(), entry.getRound(), entry.getPhase(), entry.getContent(),
            entry.getStatus(), NoticeRoles.format(entry.getGmtCreate()), entry.getUserName(),
            entry.getReviewerName(), entry.getReviewComment(), NoticeRoles.format(entry.getReviewedAt()), images);
    }

    private Map<Long, List<SupervisorNoticeEntry>> entriesByNoticeIds(List<Long> noticeIds) {
        Map<Long, List<SupervisorNoticeEntry>> result = new HashMap<>();
        if (noticeIds.isEmpty()) {
            return result;
        }
        List<SupervisorNoticeEntry> rows = mEntryMapper.selectList(new QueryWrapper<SupervisorNoticeEntry>()
            .in("notice_id", noticeIds));
        for (SupervisorNoticeEntry row : rows) {
            result.computeIfAbsent(row.getNoticeId(), key -> new ArrayList<>()).add(row);
        }
        result.values().forEach(list -> list.sort(Comparator.comparingInt(SupervisorNoticeEntry::getRound)));
        return result;
    }

    private Map<Long, List<ImageVo>> imagesByEntryIds(List<Long> entryIds) {
        Map<Long, List<String>> names = mFileStorage.fileNamesByBusinessIds(NoticeAttachment.BIZ_TYPE, entryIds);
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
            mFileStorage.attach(file, NoticeAttachment.BIZ_TYPE, entryId);
        }
    }

    private SupervisorNoticeEntry newEntry(Long noticeId, Integer round, String phase,
                                            String content, CurrentUser.Principal user) {
        SupervisorNoticeEntry entry = new SupervisorNoticeEntry();
        entry.setNoticeId(noticeId);
        entry.setRound(round);
        entry.setPhase(phase);
        entry.setContent(content.trim());
        entry.setStatus(NoticeRoles.STATUS_PENDING);
        entry.setUserId(user.userId());
        entry.setUserName(user.username());
        return entry;
    }

    private void setTenderSnapshot(SupervisorNotice notice, CurrentUser.Principal user) {
        if (user.tenderId() == null || mTenderMapper == null) {
            throw new BizException("操作人未绑定标段");
        }
        Tender tender = mTenderMapper.selectById(user.tenderId());
        if (tender == null) {
            throw new BizException("操作人所在标段不存在");
        }
        notice.setTenderId(tender.getId());
        notice.setTenderName(tender.getTenderName());
    }

    private int nextSerial(Long issuerId) {
        SupervisorNotice last = mNoticeMapper.selectOne(new QueryWrapper<SupervisorNotice>()
            .eq("issuer_id", issuerId).orderByDesc("serial_no").last("LIMIT 1"));
        return last == null || last.getSerialNo() == null ? 1 : last.getSerialNo() + 1;
    }

    private int nextRound(Long noticeId) {
        SupervisorNoticeEntry last = mEntryMapper.selectOne(new QueryWrapper<SupervisorNoticeEntry>()
            .eq("notice_id", noticeId).orderByDesc("round").last("LIMIT 1"));
        return last == null || last.getRound() == null ? 1 : last.getRound() + 1;
    }

    private SupervisorNotice requireNotice(Long id) {
        if (id == null) {
            throw new BizException("通知单不存在");
        }
        SupervisorNotice notice = mNoticeMapper.selectById(id);
        if (notice == null) {
            throw new BizException("通知单不存在");
        }
        return notice;
    }

    private SupervisorNoticeEntry requireEntry(Long id) {
        SupervisorNoticeEntry entry = mEntryMapper.selectById(id);
        if (entry == null) {
            throw new BizException("通知单不存在");
        }
        return entry;
    }
}
