package dev.dasell.offer.data.entity;

import dev.dasell.offer.data.enums.OfferCancelReason;
import dev.dasell.offer.data.enums.OfferStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

/** 거래 제안. 매물·가격·거래일·장소를 묶는다. 상태 변경은 조건부 UPDATE로만 한다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "trade_offer")
public class TradeOffer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long chatRoomId;

    @Column(nullable = false)
    private Long listingId;

    @Column(nullable = false)
    private Long sellerId;

    @Column(nullable = false)
    private Long buyerId;

    @Column(nullable = false)
    private Long proposedBy;

    @Column(nullable = false)
    private long price;

    @Column(nullable = false)
    private LocalDate tradeDate;

    @Column(nullable = false, length = 100)
    private String place;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OfferStatus status;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private OfferCancelReason cancelReason;

    private Instant agreedAt;

    private Instant paymentDueAt;

    @Column(nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    public static TradeOffer propose(ChatRoom room, Long proposedBy, long price, LocalDate tradeDate, String place) {
        TradeOffer o = new TradeOffer();
        o.chatRoomId = room.getId();
        o.listingId = room.getListingId();
        o.sellerId = room.getSellerId();
        o.buyerId = room.getBuyerId();
        o.proposedBy = proposedBy;
        o.price = price;
        o.tradeDate = tradeDate;
        o.place = place.trim();
        o.status = OfferStatus.PROPOSED;
        return o;
    }
}
