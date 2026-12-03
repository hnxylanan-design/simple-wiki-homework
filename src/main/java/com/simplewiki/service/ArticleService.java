package com.simplewiki.service;

import com.simplewiki.auth.UserSession;
import com.simplewiki.common.PageResult;
import com.simplewiki.dto.SubmitArticleRequest;
import com.simplewiki.dto.RevisionRequest;
import com.simplewiki.entity.ArticleVersion;
import com.simplewiki.vo.RecentChangeVO;
import com.simplewiki.vo.VersionDetailVO;
import com.simplewiki.entity.ArticleStatus;
import com.simplewiki.vo.ArticleDetailVO;
import com.simplewiki.vo.ArticlePublicVO;
import com.simplewiki.vo.ArticleSubmissionVO;
import java.util.List;

public interface ArticleService {
    default List<ArticlePublicVO> searchPublished(String keyword) {
        return searchPublished(keyword, null);
    }

    List<ArticlePublicVO> searchPublished(String keyword, Long categoryId);
    List<ArticlePublicVO> listPublished();
    PageResult<ArticlePublicVO> publishedPage(long current, long size, String keyword, Long categoryId);
    PageResult<RecentChangeVO> recentChanges(long current, long size, String range, Long categoryId, String author);
    ArticleDetailVO detail(long id);
    ArticleSubmissionVO revise(long id, RevisionRequest request, UserSession author);
    ArticleSubmissionVO draft(long id, UserSession author);
    void deleteDraft(long id, UserSession author);
    List<ArticleVersion.Summary> history(long id);
    List<ArticleVersion.Archive> archives(long id);
    VersionDetailVO version(long id, int version);
    VersionDetailVO reviewBase(long id);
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
