package com.nicodev.iwanit.model.mapper;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.nicodev.iwanit.model.Article;
import com.nicodev.iwanit.model.Offer;
import com.nicodev.iwanit.model.Seller;
import com.nicodev.iwanit.model.dto.OfferRequestDto;
import com.nicodev.iwanit.model.dto.OfferResponseDto;

@Component
public class OfferMapper {

  public OfferResponseDto mapOfferToResponseDto(Offer offer) {
    return new OfferResponseDto(offer.getId(), offer.getName(), offer.getDescription(), offer.getPrice(),
        offer.getArticle().getId(), offer.getSeller().getId(), List.copyOf(offer.getImages()));
  }

  public Offer mapRequestDtoToOffer(OfferRequestDto offerRequestDto, Article article, Seller seller) {
    Offer offer = new Offer();
    offer.setName(offerRequestDto.name());
    offer.setDescription(offerRequestDto.description());
    offer.setPrice(offerRequestDto.price());
    offer.setArticle(article);
    offer.setSeller(seller);
    if (offerRequestDto.images() != null) {
      offer.setImages(new ArrayList<>(offerRequestDto.images()));
    }
    return offer;
  }
}
