package com.simplewiki.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.simplewiki.auth.UserRole;
import com.simplewiki.auth.UserSession;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.PageResult;
import com.simplewiki.common.InputText;
import com.simplewiki.mapper.ActivityMapper;
import com.simplewiki.mapper.MaintenanceMapper;
import com.simplewiki.service.ActivityService;
import com.simplewiki.entity.EditorApplication;
import com.simplewiki.entity.EditorApplicationStatus;
import com.simplewiki.entity.User;
import com.simplewiki.mapper.EditorApplicationMapper;
import com.simplewiki.service.EditorApplicationService;
import com.simplewiki.vo.EditorApplicationVO;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EditorApplicationServiceImpl implements EditorApplicationService {
    private final EditorApplicationMapper applications;
    private final ActivityMapper activity;
    private final MaintenanceMapper maintenance;

    @Override
    public List<EditorApplicationVO> mine(UserSession user) {
        return applications.selectList(Wrappers.<EditorApplication>lambdaQuery()
                        .eq(EditorApplication::getUsername, user.username())
                        .orderByDesc(EditorApplication::getCreatedAt, EditorApplication::getId)
                        .last("LIMIT 20"))
                .stream().map(EditorApplicationVO::from).toList();
    }

    @Override
    @Transactional
    public EditorApplicationVO apply(String reason, UserSession user) {
        // 同一账号的提交串行检查，避免生成两条待审申请。
        User account = applications.lockUserForApply(user.username());
        if (account == null || account.getRole() != UserRole.USER) {
            throw new BusinessException(HttpStatus.CONFLICT, "当前账号已无法申请编辑权限");
        }
        if (applications.exists(Wrappers.<EditorApplication>lambdaQuery()
                .eq(EditorApplication::getUsername, account.getUsername())
                .eq(EditorApplication::getStatus, EditorApplicationStatus.PENDING))) {
            throw new BusinessException(HttpStatus.CONFLICT, "已有待审核的编辑者申请");
        }
        EditorApplication row = new EditorApplication();
        row.setUsername(account.getUsername());
        row.setDisplayName(account.getDisplayName());
        row.setReason(InputText.required(reason, "申请理由", 500));
        row.setStatus(EditorApplicationStatus.PENDING);
        applications.insert(row);
        return EditorApplicationVO.from(applications.selectById(row.getId()));
    }

    @Override
    public PageResult<EditorApplicationVO> reviewPage(long current, long size, String status, String q) {
        if (current < 1 || size < 1 || current - 1 > Long.MAX_VALUE / size) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "分页参数超出有效范围");
        }
        if (!Set.of("", "PENDING", "APPROVED", "REJECTED", "WITHDRAWN", "REVOKED").contains(status)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "未知的审核状态");
        }
        String keyword = q == null || q.isBlank() ? "" : InputText.required(q, "搜索关键词", 100);
        keyword = keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return PageResult.from(applications.selectReviewPage(new Page<>(current, size), status, keyword)
                .convert(EditorApplicationVO::from));
    }

    @Override
    @Transactional
    public EditorApplicationVO approve(long id, UserSession reviewer) {
        EditorApplication row = review(id, reviewer, EditorApplicationStatus.APPROVED, null);
        if (applications.promoteToEditor(row.getUsername()) != 1) {
            throw new BusinessException(HttpStatus.CONFLICT, "申请账号已无法升级为编辑者");
        }
        activity.notifyUser(row.getUsername(), "编辑者资格申请已通过。", "QUALIFICATION", null);
        return EditorApplicationVO.from(row);
    }

    @Override
    @Transactional
    public EditorApplicationVO reject(long id, String reason, UserSession reviewer) {
        String note = InputText.required(reason, "驳回原因", 500);
        EditorApplication row = review(id, reviewer, EditorApplicationStatus.REJECTED, note);
        activity.notifyUser(row.getUsername(), "编辑者资格申请被驳回：" + note, "QUALIFICATION", null);
        return EditorApplicationVO.from(row);
    }

    @Override
    @Transactional
    public void withdraw(long id, UserSession user) {
        int changed = applications.update(null, Wrappers.<EditorApplication>lambdaUpdate()
                .eq(EditorApplication::getId, id).eq(EditorApplication::getUsername, user.username())
                .eq(EditorApplication::getStatus, EditorApplicationStatus.PENDING)
                .set(EditorApplication::getStatus, EditorApplicationStatus.WITHDRAWN));
        if (changed == 0) {
            EditorApplication row = applications.selectById(id);
            if (row == null || !user.username().equals(row.getUsername())) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "编辑者申请不存在");
            }
            throw new BusinessException(HttpStatus.CONFLICT, "仅待审申请可撤回");
        }
    }

    @Override
    @Transactional
    public void revoke(String username, String reason, UserSession reviewer) {
        String note = InputText.required(reason, "撤销原因", 500);
        if (applications.revokeEditor(username) != 1) {
            throw new BusinessException(HttpStatus.CONFLICT, "该用户当前没有编辑资格");
        }
        applications.update(null, Wrappers.<EditorApplication>lambdaUpdate()
                .eq(EditorApplication::getUsername, username)
                .eq(EditorApplication::getStatus, EditorApplicationStatus.APPROVED)
                .set(EditorApplication::getStatus, EditorApplicationStatus.REVOKED)
                .set(EditorApplication::getReviewerUsername, reviewer.username())
                .set(EditorApplication::getReviewerName, reviewer.displayName())
                .set(EditorApplication::getReviewNote, note)
                .set(EditorApplication::getReviewedAt, LocalDateTime.now()));
        activity.notifyUser(username, "编辑者资格已撤销：" + note, "QUALIFICATION", null);
        maintenance.log("EDITOR_REVOKE", reviewer.username(), "撤销 " + username + " 的编辑资格：" + note);
    }

    @Override
    public PageResult<EditorApplicationMapper.EditorAccount> editors(long current, long size) {
        return PageResult.from(applications.activeEditors(ActivityService.page(current, size)));
    }

    private EditorApplication review(long id, UserSession reviewer, EditorApplicationStatus status, String note) {
        int changed = applications.update(null, Wrappers.<EditorApplication>lambdaUpdate()
                .eq(EditorApplication::getId, id)
                .eq(EditorApplication::getStatus, EditorApplicationStatus.PENDING)
                .set(EditorApplication::getStatus, status)
                .set(EditorApplication::getReviewerUsername, reviewer.username())
                .set(EditorApplication::getReviewerName, reviewer.displayName())
                .set(EditorApplication::getReviewNote, note)
                .set(EditorApplication::getReviewedAt, LocalDateTime.now()));
        EditorApplication row = applications.selectById(id);
        if (row == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "编辑者申请不存在");
        }
        if (changed == 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "该申请已处理");
        }
        return row;
    }

}
