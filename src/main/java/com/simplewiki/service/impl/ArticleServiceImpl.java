package com.simplewiki.service.impl;

import com.simplewiki.entity.Article;
import com.simplewiki.entity.ArticleSummary;
import com.simplewiki.mapper.ArticleMapper;
import com.simplewiki.service.ArticleService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ArticleServiceImpl implements ArticleService {

    private final ArticleMapper articleMapper;

    public ArticleServiceImpl(ArticleMapper articleMapper) {
        this.articleMapper = articleMapper;
    }

    @Override
    public List<ArticleSummary> searchPublished(String keyword) {
        return articleMapper.searchPublished(keyword);
    }

    @Override
    public Optional<Article> findPublishedById(long id) {
        return articleMapper.findPublishedById(id);
    }
}
