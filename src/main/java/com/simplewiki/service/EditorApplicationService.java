package com.simplewiki.service;

import com.simplewiki.auth.UserSession;
import com.simplewiki.dto.EditorApplyRequest;
import com.simplewiki.dto.EditorQuizSubmitRequest;
import com.simplewiki.vo.EditorQuizVO;
import com.simplewiki.common.PageResult;
import com.simplewiki.mapper.EditorApplicationMapper;
import com.simplewiki.vo.EditorApplicationVO;
import java.util.List;

public interface EditorApplicationService {
    List<EditorApplicationVO> mine(UserSession user);

    EditorApplicationVO apply(EditorApplyRequest request, UserSession user);
    EditorQuizVO.Status quizStatus(UserSession user);
    EditorQuizVO.Started startQuiz(UserSession user);
    EditorQuizVO.Graded submitQuiz(EditorQuizSubmitRequest request, UserSession user);

    PageResult<EditorApplicationVO> reviewPage(long current, long size, String status, String q);

    EditorApplicationVO approve(long id, UserSession reviewer);

    EditorApplicationVO reject(long id, String reason, UserSession reviewer);
    void withdraw(long id, UserSession user);

    void revoke(String username, String reason, UserSession reviewer);

    PageResult<EditorApplicationMapper.EditorAccount> editors(long current, long size);
}
