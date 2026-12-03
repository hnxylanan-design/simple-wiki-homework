package com.simplewiki.controller;

import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.RequireRole;
import com.simplewiki.auth.UserRole;
import com.simplewiki.mapper.EditorApplicationMapper;
import com.simplewiki.common.PageResult;
import com.simplewiki.common.Result;
import com.simplewiki.dto.EditorApplyRequest;
import com.simplewiki.dto.EditorQuizSubmitRequest;
import com.simplewiki.dto.RejectArticleRequest;
import com.simplewiki.service.EditorApplicationService;
import com.simplewiki.vo.EditorApplicationVO;
import com.simplewiki.vo.EditorQuizVO;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/editor-applications")
@RequiredArgsConstructor
public class EditorApplicationController {
    private final EditorApplicationService applications;
    private final AuthService auth;

    @GetMapping("/quiz/status")
    @RequireRole(UserRole.USER)
    public Result<EditorQuizVO.Status> quizStatus(HttpServletRequest request) {
        return Result.success(applications.quizStatus(auth.currentUser(request)));
    }

    @PostMapping("/quiz/start")
    @RequireRole(UserRole.USER)
    public Result<EditorQuizVO.Started> startQuiz(HttpServletRequest request) {
        return Result.success(applications.startQuiz(auth.currentUser(request)));
    }

    @PostMapping("/quiz/submit")
    @RequireRole(UserRole.USER)
    public Result<EditorQuizVO.Graded> submitQuiz(@RequestBody EditorQuizSubmitRequest body,
                                                  HttpServletRequest request) {
        return Result.success(applications.submitQuiz(body, auth.currentUser(request)));
    }

    @GetMapping("/mine")
    @RequireRole
    public Result<List<EditorApplicationVO>> mine(HttpServletRequest request) {
        return Result.success(applications.mine(auth.currentUser(request)));
    }

    @PostMapping
    @RequireRole(UserRole.USER)
    public ResponseEntity<Result<EditorApplicationVO>> apply(@RequestBody(required = false) EditorApplyRequest body,
                                                              HttpServletRequest request) {
        EditorApplicationVO created = applications.apply(body, auth.currentUser(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(new Result<>(201, "申请已提交", created));
    }

    @GetMapping
    @RequireRole(UserRole.REVIEWER)
    public Result<PageResult<EditorApplicationVO>> reviewPage(
            @RequestParam(defaultValue = "1") long current, @RequestParam(defaultValue = "10") long size,
            @RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "") String q) {
        return Result.success(applications.reviewPage(current, size, status, q));
    }

    @PostMapping("/{id}/approve")
    @RequireRole(UserRole.REVIEWER)
    public Result<EditorApplicationVO> approve(@PathVariable long id, HttpServletRequest request) {
        return Result.success(applications.approve(id, auth.currentUser(request)));
    }

    @PostMapping("/{id}/reject")
    @RequireRole(UserRole.REVIEWER)
    public Result<EditorApplicationVO> reject(@PathVariable long id,
            @RequestBody(required = false) RejectArticleRequest body, HttpServletRequest request) {
        return Result.success(applications.reject(id, body == null ? null : body.reason(), auth.currentUser(request)));
    }
    @PostMapping("/{id}/withdraw")
    @RequireRole(UserRole.USER)
    public Result<Void> withdraw(@PathVariable long id, HttpServletRequest request) {
        applications.withdraw(id, auth.currentUser(request));
        return Result.success("已撤回申请", null);
    }

    @GetMapping("/editors")
    @RequireRole(UserRole.REVIEWER)
    public Result<PageResult<EditorApplicationMapper.EditorAccount>> editors(
            @RequestParam(defaultValue = "1") long current, @RequestParam(defaultValue = "10") long size) {
        return Result.success(applications.editors(current, size));
    }

    @PostMapping("/editors/{username}/revoke")
    @RequireRole(UserRole.REVIEWER)
    public Result<Void> revoke(@PathVariable String username, @RequestBody RejectArticleRequest body,
                               HttpServletRequest request) {
        applications.revoke(username, body.reason(), auth.currentUser(request));
        return Result.success("已撤销编辑资格", null);
    }
}
