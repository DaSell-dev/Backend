package dev.dasell.offer.data.repository;

import dev.dasell.offer.data.entity.TradeOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TradeOfferRepository extends JpaRepository<TradeOffer, Long> {
    List<TradeOffer> findByDealIdOrderByIdDesc(Long dealId);
}
