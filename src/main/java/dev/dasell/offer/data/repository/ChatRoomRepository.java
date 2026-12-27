package dev.dasell.offer.data.repository;

import dev.dasell.offer.data.entity.ChatRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {
    Optional<ChatRoom> findByListingIdAndBuyerId(Long listingId, Long buyerId);

    /** 같은 구매자가 동시에 두 번 눌러도 방은 하나. UNIQUE (listing_id, buyer_id) 충돌은 무시한다. */
    @Modifying
    @Query(value = """
            INSERT INTO chat_room (listing_id, seller_id, buyer_id) VALUES (:listingId, :sellerId, :buyerId)
            ON CONFLICT (listing_id, buyer_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("listingId") Long listingId, @Param("sellerId") Long sellerId,
                       @Param("buyerId") Long buyerId);
}
