package com.simplewiki.service;

import com.simplewiki.auth.UserSession;
import com.simplewiki.common.PageResult;
import com.simplewiki.dto.SubmitArticleRequest;
import com.simplewiki.entity.ArticleStatus;
import com.simplewiki.vo.ArticleDetailVO;
import com.simplewiki.vo.ArticlePublicVO;
import com.simplewiki.vo.ArticleSubmissionVO;
import java.util.List;

public interface ArticleService {
    List<ArticlePublicVO> searchPublished(String keyword);
    List<ArticlePublicVO> listPublished();
    PageResult<ArticlePublicVO> publishedPage(long current, long size, String keyword, Long categoryId);
    ArticleDetailVO detail(long id);
    ArticleSubmissionVO submit(SubmitArticleRequest request, UserSession author);
    PageResult<ArticleSubmissionVO> mine(long current, long size, UserSession author, ArticleStatus status,
                                         String keyword, Long categoryId);
    PageResult<ArticleSubmissionVO> reviewPage(long current, long size, String status, String keyword, Long categoryId);
    PageResult<ArticleSubmissionVO> pending(long current, long size);
    ArticleSubmissionVO approve(long id, UserSession reviewer);
    ArticleSubmissionVO reject(long id, String reason, UserSession reviewer);
    void offline(long id);
    void withdraw(long id, UserSession author);
    ArticleSubmissionVO restore(long id);
}
