package com.nicodev.iwanit.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "articles")
public class Article {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "name", nullable = false)
  private String name;
  @Column(name = "description", nullable = false, columnDefinition = "TEXT")
  private String description;
  @Column(name = "price", nullable = false, precision = 10, scale = 2)
  private BigDecimal price;
  // Default value fills the column for articles created before it existed
  @Enumerated(EnumType.STRING)
  @ColumnDefault("'AVAILABLE'")
  @Column(name = "status", nullable = false)
  private StatusArticle status;

  @ManyToOne
  @JoinColumn(name = "buyer_id", nullable = false)
  private Buyer buyer;

  @OneToMany(mappedBy = "article")
  private List<Offer> offers = new ArrayList<>();

  public Article() {
  }

  public Article(String name, String description, BigDecimal price, Buyer buyer) {
    this.name = name;
    this.description = description;
    this.price = price;
    this.buyer = buyer;
    this.status = StatusArticle.AVAILABLE;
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

  public Long getId() {
    return id;
  }

  public Buyer getBuyer() {
    return buyer;
  }

  public void setBuyer(Buyer buyer) {
    this.buyer = buyer;
  }

  public List<Offer> getOffers() {
    return offers;
  }

  public void setOffers(List<Offer> offers) {
    this.offers = offers;
  }

  public StatusArticle getStatus() {
    return status;
  }

  public void setStatus(StatusArticle status) {
    this.status = status;
  }
}
