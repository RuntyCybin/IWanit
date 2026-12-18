package com.nicodev.iwanit.service;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import com.nicodev.iwanit.exception.ArticleNotAvailableException;
import com.nicodev.iwanit.exception.BuyerNotFoundException;
import com.nicodev.iwanit.exception.OfferNotFoundException;
import com.nicodev.iwanit.exception.PaymentAlreadyCompletedException;
import com.nicodev.iwanit.exception.PaymentGatewayException;
import com.nicodev.iwanit.exception.PaymentNotFoundException;
import com.nicodev.iwanit.model.Article;
import com.nicodev.iwanit.model.Buyer;
import com.nicodev.iwanit.model.Offer;
import com.nicodev.iwanit.model.Payment;
import com.nicodev.iwanit.model.Role;
import com.nicodev.iwanit.model.StatusArticle;
import com.nicodev.iwanit.model.StatusOffer;
import com.nicodev.iwanit.model.StatusPayment;
import com.nicodev.iwanit.model.dto.PaymentRequestDto;
import com.nicodev.iwanit.model.dto.PaymentResponseDto;
import com.nicodev.iwanit.model.mapper.PaymentMapper;
import com.nicodev.iwanit.repository.ArticleRepository;
import com.nicodev.iwanit.repository.BuyerRepository;
import com.nicodev.iwanit.repository.OfferRepository;
import com.nicodev.iwanit.repository.PaymentRepository;
import com.nicodev.iwanit.security.AuthenticatedUser;
import com.nicodev.iwanit.security.StripeWebhookVerifier;
import com.stripe.StripeClient;
import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.PaymentIntent;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;

import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class PaymentServiceImpl implements PaymentService {

  private final PaymentRepository paymentRepository;
  private final BuyerRepository buyerRepository;
  private final OfferRepository offerRepository;
  private final PaymentMapper paymentMapper;
  private final AuthenticatedUser authenticatedUser;
  private final ArticleRepository articleRepository;
  private final StripeWebhookVerifier stripeWebhookVerifier;
  private final StripeClient stripeClient;
  private final Logger logger = LoggerFactory.getLogger(PaymentServiceImpl.class);

  /**
   * The buyer of an article pays the offer they accepted for it.
   * A new payment is created for every attempt, so a buyer can retry after a
   * failed one, but an offer can only have one completed payment.
   */
  @Override
  @Transactional
  public PaymentResponseDto createPayment(PaymentRequestDto paymentRequestDto) {
    Objects.requireNonNull(paymentRequestDto, "PaymentRequestDto must not be null");

    Buyer buyer = buyerRepository.findById(paymentRequestDto.buyerId())
        .orElseThrow(() -> new BuyerNotFoundException(paymentRequestDto.buyerId()));
    Offer offer = offerRepository.findById(paymentRequestDto.offerId())
        .orElseThrow(() -> new OfferNotFoundException(paymentRequestDto.offerId()));

    if (!authenticatedUser.isOwner(Role.BUYER, buyer.getUser())) {
      throw new AccessDeniedException("Buyers can only create their own payments");
    }
    Article article = offer.getArticle();
    if (!article.getBuyer().getId().equals(buyer.getId())) {
      throw new AccessDeniedException("Only the article's buyer can pay its offers");
    }
    if (paymentRepository.existsByOfferIdAndStatus(offer.getId(), StatusPayment.COMPLETED)) {
      throw new PaymentAlreadyCompletedException(offer.getId());
    }
    // The article only becomes BOUGHT once Stripe confirms a payment
    if (article.getStatus() == StatusArticle.BOUGHT || offer.getStatus() == StatusOffer.REJECTED) {
      throw new ArticleNotAvailableException(article.getId());
    }

    Payment payment = paymentRepository.save(new Payment(paymentRequestDto.paymentMethod(), buyer, offer));
    PaymentIntent paymentIntent = createStripePaymentIntent(payment);
    payment.setProviderPaymentId(paymentIntent.getId());

    return paymentMapper.mapPaymentToResponseDto(payment, paymentIntent.getClientSecret());
  }

  /**
   * Creates the PaymentIntent the buyer confirms from the front end. The result
   * arrives later through the webhook, matched by its id.
   */
  private PaymentIntent createStripePaymentIntent(Payment payment) {
    PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
        // Stripe expects the amount in the smallest currency unit (cents)
        .setAmount(payment.getAmount().movePointRight(2).longValueExact())
        .setCurrency(payment.getCurrency().toLowerCase(Locale.ROOT))
        .putMetadata("paymentId", payment.getId().toString())
        .putMetadata("offerId", payment.getOffer().getId().toString())
        // Card, Apple Pay, Google Pay... whatever is enabled in the Stripe dashboard
        .setAutomaticPaymentMethods(PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
            .setEnabled(true)
            .build())
        .build();
    // A retried request for the same payment doesn't create a second PaymentIntent.
    // The UUID keeps the key unique if payment ids are reused (e.g. after a
    // database reset), Stripe remembers keys for 24 hours
    RequestOptions options = RequestOptions.builder()
        .setIdempotencyKey("payment-" + payment.getId() + "-" + UUID.randomUUID())
        .build();

    try {
      return stripeClient.v1().paymentIntents().create(params, options);
    } catch (StripeException e) {
      throw new PaymentGatewayException("Stripe could not create the payment " + payment.getId(), e);
    }
  }

  @Override
  public PaymentResponseDto getPaymentById(Long paymentId) {
    Objects.requireNonNull(paymentId, "Payment ID must not be null");
    Payment payment = paymentRepository.findById(paymentId)
        .orElseThrow(() -> new PaymentNotFoundException(paymentId));

    // The buyer who paid or the seller who receives the payment
    if (!authenticatedUser.isOwner(Role.BUYER, payment.getBuyer().getUser())
        && !authenticatedUser.isOwner(Role.SELLER, payment.getOffer().getSeller().getUser())) {
      throw new AccessDeniedException("Not allowed to view this payment");
    }

    return paymentMapper.mapPaymentToResponseDto(payment);
  }

  @Override
  public List<PaymentResponseDto> getAllBuyerPayments(Long buyerId) {
    Objects.requireNonNull(buyerId, "Buyer ID must not be null");

    Buyer buyer = buyerRepository.findById(buyerId)
        .orElseThrow(() -> new BuyerNotFoundException(buyerId));

    if (!authenticatedUser.isOwner(Role.BUYER, buyer.getUser())) {
      throw new AccessDeniedException("Buyers can only list their own payments");
    }

    return paymentRepository.findAllByBuyerIdOrderByCreatedAtDesc(buyerId).stream()
        .map(paymentMapper::mapPaymentToResponseDto)
        .toList();
  }

  /**
   * Stripe confirms the result of a payment. Stripe can send the same event
   * more than once and the buyer can retry a failed PaymentIntent, so any
   * status can change except COMPLETED, which is final.
   */
  @Override
  @Transactional
  public void handleStripeWebhook(String payload, String signature) {
    Event event = stripeWebhookVerifier.verify(payload, signature);

    StatusPayment status = switch (event.getType()) {
      case "payment_intent.succeeded" -> StatusPayment.COMPLETED;
      case "payment_intent.payment_failed" -> StatusPayment.FAILED;
      case "payment_intent.canceled" -> StatusPayment.CANCELED;
      default -> null;
    };
    // Other event types are acknowledged without doing anything
    if (status == null) {
      return;
    }

    // getObject() is empty when the event API version doesn't match the one of
    // the SDK. Only the PaymentIntent id is used, which is the same in every
    // version, so it's read anyway instead of failing and making Stripe retry
    EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
    PaymentIntent paymentIntent = (PaymentIntent) deserializer.getObject()
        .orElseGet(() -> {
          logger.warn("Stripe event {} has API version {}, reading it anyway", event.getId(),
              event.getApiVersion());
          return readUnsafe(deserializer, event.getId());
        });

    paymentRepository.findByProviderPaymentId(paymentIntent.getId())
        .ifPresentOrElse(payment -> {
          if (payment.getStatus() == StatusPayment.COMPLETED || payment.getStatus() == status) {
            return;
          }
          payment.setStatus(status);
          if (status == StatusPayment.COMPLETED) {
            markArticleAsBought(payment.getOffer());
          }
        }, () -> logger.warn("No payment found for Stripe PaymentIntent {}", paymentIntent.getId()));
  }

  private PaymentIntent readUnsafe(EventDataObjectDeserializer deserializer, String eventId) {
    try {
      return (PaymentIntent) deserializer.deserializeUnsafe();
    } catch (EventDataObjectDeserializationException e) {
      throw new IllegalStateException("Stripe event " + eventId + " could not be read", e);
    }
  }

  /**
   * The paid offer wins the article and the rest are rejected. The article is
   * kept as BOUGHT instead of deleted, payments reference its offers.
   */
  private void markArticleAsBought(Offer offer) {
    Article article = offer.getArticle();
    if (article.getStatus() == StatusArticle.BOUGHT) {
      // Two offers of the same article paid at the same time, needs a refund
      logger.error("Article {} was already bought, payment for offer {} must be refunded",
          article.getId(), offer.getId());
      return;
    }

    article.getOffers().stream()
        .filter(other -> !other.getId().equals(offer.getId()))
        .forEach(other -> other.setStatus(StatusOffer.REJECTED));
    offer.setStatus(StatusOffer.ACCEPTED);
    article.setStatus(StatusArticle.BOUGHT);
    offerRepository.saveAll(article.getOffers());
    articleRepository.save(article);
  }

}
