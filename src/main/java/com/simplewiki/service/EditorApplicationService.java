package com.simplewiki.service;

import com.simplewiki.auth.UserSession;
import com.simplewiki.common.PageResult;
import com.simplewiki.mapper.EditorApplicationMapper;
import com.simplewiki.vo.EditorApplicationVO;
import java.util.List;

public interface EditorApplicationService {
    List<EditorApplicationVO> mine(UserSession user);

    EditorApplicationVO apply(String reason, UserSession user);

    PageResult<EditorApplicationVO> reviewPage(long current, long size, String status, String q);

    EditorApplicationVO approve(long id, UserSession reviewer);

    EditorApplicationVO reject(long id, String reason, UserSession reviewer);
    void withdraw(long id, UserSession user);

    void revoke(String username, String reason, UserSession reviewer);

    PageResult<EditorApplicationMapper.EditorAccount> editors(long current, long size);
}
