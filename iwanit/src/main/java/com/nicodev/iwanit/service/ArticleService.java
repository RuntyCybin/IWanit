package com.nicodev.iwanit.service;

import java.util.List;

import com.nicodev.iwanit.model.dto.ArticleRequestDto;
import com.nicodev.iwanit.model.dto.ArticleResponseDto;
import com.nicodev.iwanit.model.dto.ArticleWithOffersCountDto;

public interface ArticleService {

  ArticleResponseDto createArticle(ArticleRequestDto articleRequestDto);

  ArticleResponseDto updateArticle(ArticleRequestDto articleRequestDto, Long id);

  void deleteArticle(Long id);

  ArticleResponseDto getArticleById(Long id);

  List<ArticleResponseDto> getAllBuyerArticles(Long buyerId);

  List<ArticleResponseDto> getAllArticles();

  List<ArticleWithOffersCountDto> getAllArticlesWithCountByBuyerId();

  String suggestArticleDescriptionByTitle(String title);
}
