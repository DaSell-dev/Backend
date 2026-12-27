package dev.dasell.offer.service;

import dev.dasell.common.response.GlobalResponse;
import dev.dasell.common.time.TimeConfiguration;
import dev.dasell.listing.data.entity.Listing;
import dev.dasell.listing.data.enums.ListingStatus;
import dev.dasell.listing.data.enums.SaleType;
import dev.dasell.listing.data.exception.ListingNotFoundException;
import dev.dasell.listing.data.repository.ListingRepository;
import dev.dasell.offer.data.dto.request.OfferRequestDto;
import dev.dasell.offer.data.dto.response.DealResponseDto;
import dev.dasell.offer.data.dto.response.OfferResponseDto;
import dev.dasell.offer.data.entity.ChatRoom;
import dev.dasell.offer.data.entity.TradeDeal;
import dev.dasell.offer.data.entity.TradeOffer;
import dev.dasell.offer.data.enums.DealStatus;
import dev.dasell.offer.data.exception.ChatRoomForbiddenException;
import dev.dasell.offer.data.exception.ChatRoomNotFoundException;
import dev.dasell.offer.data.exception.DealNotFoundException;
import dev.dasell.offer.data.exception.ListingNotAvailableException;
import dev.dasell.offer.data.exception.OfferNotFoundException;
import dev.dasell.offer.data.exception.OfferNotPendingException;
import dev.dasell.offer.data.exception.OfferOwnListingException;
import dev.dasell.offer.data.exception.OfferSelfActionException;
import dev.dasell.offer.data.exception.TradeDateInvalidException;
import dev.dasell.offer.data.repository.ChatRoomRepository;
import dev.dasell.offer.data.repository.TradeDealRepository;
import dev.dasell.offer.data.repository.TradeOfferRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 거래 제안. 규칙의 원본은 노션 "결제 흐름 설계" 3장.
 * - trade_deal(채팅방의 협상 하나)이 진행 상태를 갖고, trade_offer(제안 기록)는 쌓기만 한다
 * - 첫 연락은 제안이다. 구매자가 가격·거래일·장소를 보내면 채팅방과 협상이 생긴다
 * - 이후 두 사람 모두 역제안할 수 있다. 대기 제안은 협상의 pending_offer_id 하나뿐이다
 * - 수락은 대기 제안을 받은 쪽만. 매물 예약과 협상 예약은 한 트랜잭션의 조건부 UPDATE 두 개
 */
@Service
@RequiredArgsConstructor
public class OfferService {
    static final int MAX_DAYS_AHEAD = 14;
    static final Duration PAYMENT_WINDOW = Duration.ofHours(24);

    private final ChatRoomRepository chatRoomRepository;
    private final TradeDealRepository dealRepository;
    private final TradeOfferRepository offerRepository;
    private final ListingRepository listingRepository;
    private final EntityManager entityManager;
    private final Clock clock;

    @Transactional
    public GlobalResponse<DealResponseDto> firstContact(Long buyerId, Long listingId, OfferRequestDto request) {
        Listing listing = listingRepository.findByIdAndDeletedAtIsNull(listingId).orElseThrow(ListingNotFoundException::new);
        if (listing.getSellerId().equals(buyerId)) {
            throw new OfferOwnListingException();
        }
        if (listing.getSaleType() != SaleType.FIXED || listing.getStatus() != ListingStatus.ON_SALE) {
            throw new ListingNotAvailableException();
        }
        chatRoomRepository.insertIfAbsent(listingId, listing.getSellerId(), buyerId);
        ChatRoom room = chatRoomRepository.findByListingIdAndBuyerId(listingId, buyerId)
                .orElseThrow(ChatRoomNotFoundException::new);
        dealRepository.insertIfNoActive(room.getId(), listingId, room.getSellerId(), buyerId);
        TradeDeal deal = dealRepository.findActiveByRoom(room.getId()).orElseThrow(DealNotFoundException::new);
        return GlobalResponse.ok(propose(deal, buyerId, request));
    }

    @Transactional
    public GlobalResponse<DealResponseDto> counter(Long userId, Long roomId, OfferRequestDto request) {
        participantRoom(userId, roomId);
        TradeDeal deal = dealRepository.findActiveByRoom(roomId).orElseThrow(OfferNotPendingException::new);
        return GlobalResponse.ok(propose(deal, userId, request));
    }

    /** 채팅방의 현재(없으면 마지막) 협상과 제안 기록. */
    @Transactional(readOnly = true)
    public GlobalResponse<DealResponseDto> deal(Long userId, Long roomId) {
        participantRoom(userId, roomId);
        TradeDeal deal = dealRepository.findLatestByRoom(roomId).orElseThrow(DealNotFoundException::new);
        return GlobalResponse.ok(view(deal));
    }

    /**
     * 수락 = 예약. 1) 매물 ON_SALE → RESERVED 2) 협상 NEGOTIATING → RESERVED (이 제안이 아직 대기 제안일 때만)
     * 3) 같은 매물의 다른 협상 종료. 1이나 2가 0행이면 예외로 전체 롤백한다.
     * 마지막 안전장치는 DB의 매물당 예약 하나 부분 UNIQUE 인덱스(uq_trade_deal_reserved).
     */
    @Transactional
    public GlobalResponse<DealResponseDto> accept(Long userId, Long offerId) {
        TradeOffer offer = offerRepository.findById(offerId).orElseThrow(OfferNotFoundException::new);
        TradeDeal deal = respondableDeal(userId, offer);
        validateTradeDate(offer.getTradeDate());
        Instant now = clock.instant();
        if (listingRepository.reserveIfOnSale(deal.getListingId(), deal.getBuyerId()) == 0) {
            throw new ListingNotAvailableException();
        }
        if (dealRepository.reserve(deal.getId(), offerId, now, paymentDueAt(now, offer.getTradeDate())) == 0) {
            throw new OfferNotPendingException();
        }
        dealRepository.closeOthers(deal.getListingId(), deal.getId());
        return GlobalResponse.ok(view(reload(deal.getId())));
    }

    /** 거절. 대기 제안만 비우고 협상은 이어진다. */
    @Transactional
    public GlobalResponse<DealResponseDto> reject(Long userId, Long offerId) {
        TradeOffer offer = offerRepository.findById(offerId).orElseThrow(OfferNotFoundException::new);
        TradeDeal deal = respondableDeal(userId, offer);
        return clear(deal, offerId);
    }

    /** 철회. 보낸 사람만. */
    @Transactional
    public GlobalResponse<DealResponseDto> withdraw(Long userId, Long offerId) {
        TradeOffer offer = offerRepository.findById(offerId).orElseThrow(OfferNotFoundException::new);
        if (!offer.getProposedBy().equals(userId)) {
            throw new ChatRoomForbiddenException();
        }
        return clear(reload(offer.getDealId()), offerId);
    }

    /** 결제 기한 = 수락 후 24시간과 거래일이 끝나는 시각(다음 날 00:00 KST) 중 빠른 쪽. */
    static Instant paymentDueAt(Instant agreedAt, LocalDate tradeDate) {
        Instant endOfTradeDate = tradeDate.plusDays(1).atStartOfDay(TimeConfiguration.KST).toInstant();
        Instant window = agreedAt.plus(PAYMENT_WINDOW);
        return window.isBefore(endOfTradeDate) ? window : endOfTradeDate;
    }

    private DealResponseDto propose(TradeDeal deal, Long proposedBy, OfferRequestDto request) {
        if (deal.getStatus() != DealStatus.NEGOTIATING) {
            throw new ListingNotAvailableException();
        }
        validateTradeDate(request.tradeDate());
        TradeOffer saved = offerRepository.saveAndFlush(
                TradeOffer.of(deal, proposedBy, request.price(), request.tradeDate(), request.place()));
        if (dealRepository.setPending(deal.getId(), deal.getPendingOfferId(), saved.getId()) == 0) {
            throw new OfferNotPendingException();
        }
        return view(reload(deal.getId()));
    }

    private GlobalResponse<DealResponseDto> clear(TradeDeal deal, Long offerId) {
        if (dealRepository.clearPending(deal.getId(), offerId) == 0) {
            throw new OfferNotPendingException();
        }
        return GlobalResponse.ok(view(reload(deal.getId())));
    }

    /** 대기 제안을 받은 쪽(참여자이고 제안자가 아닌 사람)만 수락·거절할 수 있다. */
    private TradeDeal respondableDeal(Long userId, TradeOffer offer) {
        TradeDeal deal = reload(offer.getDealId());
        if (!deal.isParticipant(userId)) {
            throw new ChatRoomForbiddenException();
        }
        if (offer.getProposedBy().equals(userId)) {
            throw new OfferSelfActionException();
        }
        if (deal.getStatus() != DealStatus.NEGOTIATING || !offer.getId().equals(deal.getPendingOfferId())) {
            throw new OfferNotPendingException();
        }
        return deal;
    }

    private ChatRoom participantRoom(Long userId, Long roomId) {
        ChatRoom room = chatRoomRepository.findById(roomId).orElseThrow(ChatRoomNotFoundException::new);
        if (!room.isParticipant(userId)) {
            throw new ChatRoomForbiddenException();
        }
        return room;
    }

    private void validateTradeDate(LocalDate tradeDate) {
        LocalDate today = LocalDate.now(clock.withZone(TimeConfiguration.KST));
        if (tradeDate.isBefore(today) || tradeDate.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw new TradeDateInvalidException();
        }
    }

    private DealResponseDto view(TradeDeal deal) {
        List<OfferResponseDto> offers = offerRepository.findByDealIdOrderByIdDesc(deal.getId()).stream()
                .map(o -> {
                    entityManager.refresh(o);
                    return OfferResponseDto.from(o);
                }).toList();
        return DealResponseDto.of(deal, offers);
    }

    private TradeDeal reload(Long dealId) {
        return dealRepository.findById(dealId).orElseThrow(DealNotFoundException::new);
    }
}
