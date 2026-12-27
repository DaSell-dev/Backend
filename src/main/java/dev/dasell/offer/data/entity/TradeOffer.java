package dev.dasell.offer.data.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.time.LocalDate;

/** 제안 기록. 가격·거래일·장소. 쌓기만 하고 고치지 않는다 (DB 트리거로도 막음). */
@Getter
@Immutable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "trade_offer")
public class TradeOffer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long dealId;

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

    @Column(nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    public static TradeOffer of(TradeDeal deal, Long proposedBy, long price, LocalDate tradeDate, String place) {
        TradeOffer o = new TradeOffer();
        o.dealId = deal.getId();
        o.chatRoomId = deal.getChatRoomId();
        o.listingId = deal.getListingId();
        o.sellerId = deal.getSellerId();
        o.buyerId = deal.getBuyerId();
        o.proposedBy = proposedBy;
        o.price = price;
        o.tradeDate = tradeDate;
        o.place = place.trim();
        return o;
    }
}
