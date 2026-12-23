package com.nicodev.iwanit.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.nicodev.iwanit.model.AcceptedOffer;

public interface AcceptedOfferRepository extends JpaRepository<AcceptedOffer, Long> {

  Optional<AcceptedOffer> findByArticleId(Long articleId);

  boolean existsByArticleId(Long articleId);

  // Fetches what the mapper reads in the same query to avoid one select per row
  @Query("""
      SELECT ao FROM AcceptedOffer ao
      JOIN FETCH ao.offer o
      JOIN FETCH o.seller
      JOIN FETCH ao.article a
      WHERE a.buyer.id = :buyerId
      ORDER BY ao.acceptedAt DESC
      """)
  List<AcceptedOffer> findAllByBuyerId(@Param("buyerId") Long buyerId);

}
