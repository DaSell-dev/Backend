package dev.dasell.listing.data.repository;

import dev.dasell.listing.data.entity.Listing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ListingRepository extends JpaRepository<Listing, Long> {
    Optional<Listing> findByIdAndDeletedAtIsNull(Long id);

    @Query(value = "SELECT EXISTS (SELECT 1 FROM category WHERE id = :id)", nativeQuery = true)
    boolean categoryExists(@Param("id") Long id);

    /** 삭제는 본인 매물이고 판매 중일 때만. 확인과 변경을 한 문장으로 해서 사이에 예약이 끼어들 수 없다. */
    @Modifying(clearAutomatically = true)
    @Query(value = """
            UPDATE listing SET deleted_at = now(), updated_at = now()
             WHERE id = :id AND seller_id = :sellerId AND status = 'ON_SALE' AND deleted_at IS NULL
            """, nativeQuery = true)
    int softDeleteIfOnSale(@Param("id") Long id, @Param("sellerId") Long sellerId);

    /** 예약 선점. 판매 중일 때만 바뀐다. 동시에 수락해도 한 명만 1행을 얻는다. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE listing SET status = 'RESERVED', buyer_id = :buyerId, updated_at = now()
             WHERE id = :id AND status = 'ON_SALE' AND deleted_at IS NULL
            """, nativeQuery = true)
    int reserveIfOnSale(@Param("id") Long id, @Param("buyerId") Long buyerId);
}
