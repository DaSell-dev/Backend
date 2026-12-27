package dev.dasell.offer.data.repository;

import dev.dasell.offer.data.entity.TradeDeal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

/** 거래 진행 상태. 모든 변경은 기대 상태를 WHERE에 넣은 조건부 UPDATE이고, 0행이면 호출한 쪽이 409로 처리한다. */
public interface TradeDealRepository extends JpaRepository<TradeDeal, Long> {
    @Query(value = """
            SELECT * FROM trade_deal WHERE chat_room_id = :roomId AND status IN ('NEGOTIATING', 'RESERVED')
            """, nativeQuery = true)
    Optional<TradeDeal> findActiveByRoom(@Param("roomId") Long roomId);

    @Query(value = "SELECT * FROM trade_deal WHERE chat_room_id = :roomId ORDER BY id DESC LIMIT 1", nativeQuery = true)
    Optional<TradeDeal> findLatestByRoom(@Param("roomId") Long roomId);

    /** 방마다 진행 중인 협상은 하나(uq_trade_deal_active). 동시에 시작해도 하나만 생긴다. */
    @Modifying
    @Query(value = """
            INSERT INTO trade_deal (chat_room_id, listing_id, seller_id, buyer_id)
            VALUES (:roomId, :listingId, :sellerId, :buyerId)
            ON CONFLICT (chat_room_id) WHERE status IN ('NEGOTIATING', 'RESERVED') DO NOTHING
            """, nativeQuery = true)
    int insertIfNoActive(@Param("roomId") Long roomId, @Param("listingId") Long listingId,
                         @Param("sellerId") Long sellerId, @Param("buyerId") Long buyerId);

    /** 새 제안을 대기 제안으로. 내가 본 대기 제안(expected)이 그대로일 때만 바뀐다. 동시 역제안은 한쪽만 이긴다. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE trade_deal SET pending_offer_id = :offerId, updated_at = now()
             WHERE id = :id AND status = 'NEGOTIATING' AND pending_offer_id IS NOT DISTINCT FROM :expected
            """, nativeQuery = true)
    int setPending(@Param("id") Long id, @Param("expected") Long expected, @Param("offerId") Long offerId);

    /** 거절·철회: 대기 제안을 비운다. 협상은 계속된다. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE trade_deal SET pending_offer_id = NULL, updated_at = now()
             WHERE id = :id AND status = 'NEGOTIATING' AND pending_offer_id = :offerId
            """, nativeQuery = true)
    int clearPending(@Param("id") Long id, @Param("offerId") Long offerId);

    /** 수락 = 예약. 그 제안이 아직 대기 제안일 때만. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE trade_deal SET status = 'RESERVED', agreed_offer_id = :offerId, pending_offer_id = NULL,
                   agreed_at = :now, payment_due_at = :due, updated_at = now()
             WHERE id = :id AND status = 'NEGOTIATING' AND pending_offer_id = :offerId
            """, nativeQuery = true)
    int reserve(@Param("id") Long id, @Param("offerId") Long offerId, @Param("now") Instant now,
                @Param("due") Instant due);

    /** 예약이 잡히면 같은 매물의 다른 협상은 끝낸다. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE trade_deal SET status = 'CLOSED', close_reason = 'OTHER_RESERVED', pending_offer_id = NULL,
                   updated_at = now()
             WHERE listing_id = :listingId AND status = 'NEGOTIATING' AND id <> :reservedId
            """, nativeQuery = true)
    int closeOthers(@Param("listingId") Long listingId, @Param("reservedId") Long reservedId);
}
