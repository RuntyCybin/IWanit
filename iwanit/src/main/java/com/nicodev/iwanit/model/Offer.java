package com.nicodev.iwanit.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "offers")
public class Offer {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "name", nullable = false)
  private String name;
  @Column(name = "description", nullable = false, columnDefinition = "TEXT")
  private String description;
  @Column(name = "price", nullable = false, precision = 10, scale = 2)
  private BigDecimal price;
  // Default value fills the column for offers created before it existed
  @Enumerated(EnumType.STRING)
  @ColumnDefault("'PENDING'")
  @Column(name = "status", nullable = false)
  private StatusOffer status = StatusOffer.PENDING;

  @ManyToOne
  @JoinColumn(name = "article_id", nullable = false)
  private Article article;

  @ManyToOne
  @JoinColumn(name = "seller_id", nullable = false)
  private Seller seller;

  // Base64 encoded images, kept in upload order
  @ElementCollection
  @CollectionTable(name = "offer_images", joinColumns = @JoinColumn(name = "offer_id"))
  @OrderColumn(name = "position")
  @Column(name = "image", nullable = false, columnDefinition = "TEXT")
  private List<String> images = new ArrayList<>();

  public Offer() {
  }

  public Offer(Long id, String name, String description, BigDecimal price) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.price = price;
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public BigDecimal getPrice() {
    return price;
  }

  public void setPrice(BigDecimal price) {
    this.price = price;
  }

  public Seller getSeller() {
    return seller;
  }

  public void setSeller(Seller seller) {
    this.seller = seller;
  }

  public Article getArticle() {
    return article;
  }

  public void setArticle(Article article) {
    this.article = article;
  }

  public StatusOffer getStatus() {
    return status;
  }

  public void setStatus(StatusOffer status) {
    this.status = status;
  }

  public List<String> getImages() {
    return images;
  }

  public void setImages(List<String> images) {
    this.images = images;
  }
}
