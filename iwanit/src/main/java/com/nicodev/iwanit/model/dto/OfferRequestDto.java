package com.nicodev.iwanit.model.dto;

import java.math.BigDecimal;
import java.util.Base64;
import java.util.List;

public record OfferRequestDto(String name, String description,
    BigDecimal price, Long articleId, Long sellerId, List<String> images) {

  public static final int MAX_IMAGES = 4;
  public static final int MAX_IMAGE_BYTES = 900 * 1024;

  public OfferRequestDto {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("Name must not be null or blank");
    }
    if (description == null || description.isBlank()) {
      throw new IllegalArgumentException("Description must not be null or blank");
    }
    if (price == null || price.signum() < 0) {
      throw new IllegalArgumentException("Price must not be null and must be non-negative");
    }
    if (articleId == null) {
      throw new IllegalArgumentException("Article ID must not be null");
    }
    if (sellerId == null) {
      throw new IllegalArgumentException("Seller ID must not be null");
    }
    // Images are optional: null means "not sent", so an update keeps the current
    // ones, while an empty list removes them
    if (images != null) {
      if (images.size() > MAX_IMAGES) {
        throw new IllegalArgumentException("An offer can have at most " + MAX_IMAGES + " images");
      }
      images.forEach(OfferRequestDto::validateBase64Image);
      images = List.copyOf(images);
    }
  }

  /**
   * Accepts plain base64 or a data URL (data:image/png;base64,...), which is
   * what the browser's FileReader.readAsDataURL produces.
   */
  private static void validateBase64Image(String image) {
    if (image == null || image.isBlank()) {
      throw new IllegalArgumentException("Images must not be null or blank");
    }
    String data = image;
    if (image.startsWith("data:")) {
      int comma = image.indexOf(',');
      if (!image.startsWith("data:image/") || comma < 0 || !image.substring(0, comma).endsWith(";base64")) {
        throw new IllegalArgumentException("Images must be base64 encoded image data URLs");
      }
      data = image.substring(comma + 1);
    }
    byte[] bytes;
    try {
      bytes = Base64.getDecoder().decode(data);
    } catch (IllegalArgumentException ex) {
      throw new IllegalArgumentException("Images must be valid base64");
    }
    // The limit applies to the decoded file, not to the base64 text (~33% larger)
    if (bytes.length > MAX_IMAGE_BYTES) {
      throw new IllegalArgumentException("Each image must be at most " + MAX_IMAGE_BYTES / 1024 + " KB");
    }
  }

}
