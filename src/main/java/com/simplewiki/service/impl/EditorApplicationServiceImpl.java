package com.simplewiki.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.simplewiki.auth.UserRole;
import com.simplewiki.auth.UserSession;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.PageResult;
import com.simplewiki.common.InputText;
import com.simplewiki.dto.EditorApplyRequest;
import com.simplewiki.dto.EditorQuizSubmitRequest;
import com.simplewiki.entity.EditorQuizAttempt;
import com.simplewiki.entity.EditorQuizQuestion;
import com.simplewiki.mapper.ActivityMapper;
import com.simplewiki.mapper.EditorQuizMapper;
import com.simplewiki.mapper.MaintenanceMapper;
import com.simplewiki.service.ActivityService;
import com.simplewiki.entity.EditorApplication;
import com.simplewiki.entity.EditorApplicationStatus;
import com.simplewiki.entity.User;
import com.simplewiki.mapper.EditorApplicationMapper;
import com.simplewiki.service.EditorApplicationService;
import com.simplewiki.vo.EditorApplicationVO;
import java.time.LocalDateTime;
import com.simplewiki.vo.EditorQuizVO;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EditorApplicationServiceImpl implements EditorApplicationService {
    private static final int TOTAL_QUESTIONS = 10;
    private static final int PASS_SCORE = 80;
    private static final Set<String> OPTIONS = Set.of("A", "B", "C", "D");

    private final EditorApplicationMapper applications;
    private final EditorQuizMapper quiz;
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
    public EditorApplicationVO apply(EditorApplyRequest request, UserSession user) {
        // 同一账号的提交串行检查，避免生成两条待审申请。
        User account = lockApplicant(user);
        if (applications.exists(Wrappers.<EditorApplication>lambdaQuery()
                .eq(EditorApplication::getUsername, account.getUsername())
                .eq(EditorApplication::getStatus, EditorApplicationStatus.PENDING))) {
            throw new BusinessException(HttpStatus.CONFLICT, "已有待审核的编辑者申请");
        }
        EditorQuizAttempt passed = quiz.passedAttempt(account.getUsername(), request == null ? null : request.quizAttemptId());
        if (passed == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请先通过百科编辑规范知识测试（80分及以上）");
        }
        EditorApplication row = new EditorApplication();
        row.setQuizAttemptId(passed.getId());
        row.setQuizScore(passed.getScore());
        row.setQuizPassedAt(passed.getSubmittedAt());
        row.setUsername(account.getUsername());
        row.setDisplayName(account.getDisplayName());
        row.setReason(InputText.required(request == null ? null : request.reason(), "申请理由", 500));
        row.setStatus(EditorApplicationStatus.PENDING);
        applications.insert(row);
        return EditorApplicationVO.from(applications.selectById(row.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public EditorQuizVO.Status quizStatus(UserSession user) {
        EditorQuizAttempt latest = quiz.latestAttempt(user.username());
        EditorQuizAttempt passed = quiz.passedAttempt(user.username(), null);
        return new EditorQuizVO.Status(passed != null, latest == null ? null : latest.getScore(),
                passed == null ? null : passed.getSubmittedAt(), latest == null ? null : latest.getId(),
                PASS_SCORE, TOTAL_QUESTIONS);
    }

    @Override
    @Transactional
    public EditorQuizVO.Started startQuiz(UserSession user) {
        User account = lockApplicant(user);
        EditorQuizAttempt open = quiz.openAttempt(account.getUsername());
        if (open != null) {
            List<Long> ids = questionIds(open);
            Map<Long, EditorQuizVO.Question> available = quiz.questions(ids).stream()
                    .collect(Collectors.toMap(EditorQuizVO.Question::id, Function.identity()));
            if (available.size() == TOTAL_QUESTIONS && ids.size() == TOTAL_QUESTIONS) {
                return new EditorQuizVO.Started(open.getId(), TOTAL_QUESTIONS, PASS_SCORE,
                        ids.stream().map(available::get).toList());
            }
            quiz.closeOpenAttempts(account.getUsername());
        }
        List<EditorQuizVO.Question> questions = quiz.randomQuestions(TOTAL_QUESTIONS);
        if (questions.size() != TOTAL_QUESTIONS) {
            throw new BusinessException(HttpStatus.CONFLICT, "启用的题目不足，暂时无法开始测试");
        }
        EditorQuizAttempt attempt = new EditorQuizAttempt();
        attempt.setUsername(account.getUsername());
        attempt.setQuestionIds(questions.stream().map(question -> Long.toString(question.id()))
                .collect(Collectors.joining(",")));
        quiz.insert(attempt);
        return new EditorQuizVO.Started(attempt.getId(), TOTAL_QUESTIONS, PASS_SCORE, questions);
    }

    @Override
    @Transactional
    public EditorQuizVO.Graded submitQuiz(EditorQuizSubmitRequest request, UserSession user) {
        if (request == null || request.attemptId() == null || request.attemptId() < 1) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择要提交的测试");
        }
        User account = lockApplicant(user);
        EditorQuizAttempt attempt = quiz.lockAttempt(request.attemptId(), account.getUsername());
        if (attempt == null) throw new BusinessException(HttpStatus.NOT_FOUND, "答题记录不存在");
        if (attempt.getSubmittedAt() != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "该测试已提交或关闭");
        }
        EditorQuizAttempt currentOpen = quiz.openAttempt(account.getUsername());
        if (currentOpen == null || !attempt.getId().equals(currentOpen.getId())) {
            throw new BusinessException(HttpStatus.CONFLICT, "请继续最近一次开始的测试");
        }
        List<Long> ids = questionIds(attempt);
        Map<Long, String> answers = request.answers();
        if (answers == null || answers.size() != ids.size() || !answers.keySet().containsAll(ids)
                || answers.values().stream().anyMatch(answer -> answer == null
                        || !OPTIONS.contains(answer.strip().toUpperCase(Locale.ROOT)))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请为本次测试的每道题选择 A、B、C 或 D");
        }
        Map<Long, EditorQuizQuestion> questions = quiz.answerKey(ids).stream()
                .collect(Collectors.toMap(EditorQuizQuestion::id, Function.identity()));
        if (ids.size() != TOTAL_QUESTIONS || questions.size() != TOTAL_QUESTIONS) {
            throw new BusinessException(HttpStatus.CONFLICT, "题目已变更，请重新开始测试");
        }
        List<EditorQuizVO.Detail> details = ids.stream().map(id -> gradeAnswer(questions.get(id), answers.get(id))).toList();
        int correctCount = (int) details.stream().filter(EditorQuizVO.Detail::correct).count();
        int score = correctCount * 10;
        boolean passed = score >= PASS_SCORE;
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        quiz.grade(attempt.getId(), score, passed, now);
        quiz.closeOpenAttempts(account.getUsername());
        return new EditorQuizVO.Graded(attempt.getId(), score, passed, correctCount, TOTAL_QUESTIONS,
                PASS_SCORE, now, details);
    }

    private User lockApplicant(UserSession user) {
        User account = applications.lockUserForApply(user.username());
        if (account == null || account.getRole() != UserRole.USER) {
            throw new BusinessException(HttpStatus.CONFLICT, "当前账号已无法申请编辑权限");
        }
        return account;
    }

    private List<Long> questionIds(EditorQuizAttempt attempt) {
        return Arrays.stream(attempt.getQuestionIds().split(",")).map(Long::valueOf).toList();
    }

    private EditorQuizVO.Detail gradeAnswer(EditorQuizQuestion question, String answer) {
        String selected = answer.strip().toUpperCase(Locale.ROOT);
        return new EditorQuizVO.Detail(question.id(), selected, question.correctOption(),
                question.correctOption().equalsIgnoreCase(selected), question.explanation());
    }

    @Override
    public PageResult<EditorApplicationVO> reviewPage(long current, long size, String status, String q) {
        if (!Set.of("", "PENDING", "APPROVED", "REJECTED", "WITHDRAWN", "REVOKED").contains(status)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "未知的审核状态");
        }
        String keyword = q == null || q.isBlank() ? "" : InputText.required(q, "搜索关键词", 100);
        keyword = InputText.escapeLike(keyword);
        return PageResult.from(applications.selectReviewPage(ActivityService.page(current, size), status, keyword)
                .convert(EditorApplicationVO::from));
    }

    @Override
    @Transactional
    public EditorApplicationVO approve(long id, UserSession reviewer) {
        // 与注销及申请提交采用相同的加锁顺序，先锁账号，再更新申请。
        EditorApplication existing = applications.selectById(id);
        if (existing == null) throw new BusinessException(HttpStatus.NOT_FOUND, "编辑者申请不存在");
        applications.lockUserForApply(existing.getUsername());
        EditorApplication row = review(id, reviewer, EditorApplicationStatus.APPROVED, null);
        if (applications.promoteToEditor(row.getUsername()) != 1) {
            throw new BusinessException(HttpStatus.CONFLICT, "申请账号已无法升级为编辑者");
        }
        quiz.closeOpenAttempts(row.getUsername());
        quiz.invalidatePassedAttempts(row.getUsername());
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
        applications.lockUserForApply(username);
        if (applications.revokeEditor(username) != 1) {
            throw new BusinessException(HttpStatus.CONFLICT, "该用户当前没有编辑资格");
        }
        quiz.closeOpenAttempts(username);
        quiz.invalidatePassedAttempts(username);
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
