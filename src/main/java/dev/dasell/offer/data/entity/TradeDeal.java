package dev.dasell.offer.data.entity;

import dev.dasell.offer.data.enums.DealCloseReason;
import dev.dasell.offer.data.enums.DealStatus;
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

/** 채팅방의 협상 하나. 거래가 지금 어디까지 왔는지의 주인. 상태 변경은 조건부 UPDATE로만 한다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "trade_deal")
public class TradeDeal {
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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DealStatus status;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private DealCloseReason closeReason;

    private Long pendingOfferId;

    private Long agreedOfferId;

    private Instant agreedAt;

    private Instant paymentDueAt;

    public boolean isParticipant(Long userId) {
        return sellerId.equals(userId) || buyerId.equals(userId);
    }
}
