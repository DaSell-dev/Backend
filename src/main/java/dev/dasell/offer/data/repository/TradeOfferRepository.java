package dev.dasell.offer.data.repository;

import dev.dasell.offer.data.entity.TradeOffer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface TradeOfferRepository extends JpaRepository<TradeOffer, Long> {
    List<TradeOffer> findByChatRoomIdOrderByIdDesc(Long chatRoomId);

    /** 역제안: 방의 대기 제안을 교체한다. 방당 대기 제안은 하나(uq_trade_offer_proposed). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE trade_offer SET status = 'CANCELED', cancel_reason = 'REPLACED', updated_at = now()
             WHERE chat_room_id = :roomId AND status = 'PROPOSED'
            """, nativeQuery = true)
    int replacePending(@Param("roomId") Long roomId);

    /** 수락. 대기 중일 때만 바뀐다. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE trade_offer SET status = 'AGREED', agreed_at = :now, payment_due_at = :due, updated_at = now()
             WHERE id = :id AND status = 'PROPOSED'
            """, nativeQuery = true)
    int agree(@Param("id") Long id, @Param("now") Instant now, @Param("due") Instant due);

    /** 예약이 잡히면 같은 매물의 다른 대기 제안을 취소한다. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE trade_offer SET status = 'CANCELED', cancel_reason = 'OTHER_RESERVED', updated_at = now()
             WHERE listing_id = :listingId AND status = 'PROPOSED' AND id <> :agreedId
            """, nativeQuery = true)
    int cancelOthers(@Param("listingId") Long listingId, @Param("agreedId") Long agreedId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE trade_offer SET status = 'CANCELED', cancel_reason = :reason, updated_at = now()
             WHERE id = :id AND status = 'PROPOSED'
            """, nativeQuery = true)
    int cancelPending(@Param("id") Long id, @Param("reason") String reason);
}
