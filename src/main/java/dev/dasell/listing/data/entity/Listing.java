package dev.dasell.listing.data.entity;

import dev.dasell.listing.data.enums.ListingStatus;
import dev.dasell.listing.data.enums.SaleType;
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
import org.locationtech.jts.geom.Point;

import java.time.Instant;

/** 매물. 상태 변경은 엔티티가 아니라 조건부 UPDATE로 한다 (CLAUDE.md). */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "listing")
public class Listing {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long sellerId;

    private Long buyerId;

    @Column(nullable = false)
    private Long categoryId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private long price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SaleType saleType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ListingStatus status;

    @Column(nullable = false, length = 100)
    private String regionName;

    @Column(nullable = false, columnDefinition = "geography(Point, 4326)")
    private Point location;

    @Column(nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    private Instant deletedAt;

    /** 즉시 판매 매물. 상태는 판매 중으로 시작한다. */
    public static Listing fixed(Long sellerId, Long categoryId, String title, String description, long price,
                                String regionName, Point location) {
        Listing l = new Listing();
        l.sellerId = sellerId;
        l.categoryId = categoryId;
        l.title = title;
        l.description = description;
        l.price = price;
        l.saleType = SaleType.FIXED;
        l.status = ListingStatus.ON_SALE;
        l.regionName = regionName;
        l.location = location;
        return l;
    }
}
