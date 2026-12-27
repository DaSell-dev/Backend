package dev.dasell.offer.service;

import dev.dasell.common.response.GlobalResponse;
import dev.dasell.common.time.TimeConfiguration;
import dev.dasell.listing.data.entity.Listing;
import dev.dasell.listing.data.enums.ListingStatus;
import dev.dasell.listing.data.enums.SaleType;
import dev.dasell.listing.data.exception.ListingNotFoundException;
import dev.dasell.listing.data.repository.ListingRepository;
import dev.dasell.offer.data.dto.request.OfferRequestDto;
import dev.dasell.offer.data.dto.response.OfferResponseDto;
import dev.dasell.offer.data.entity.ChatRoom;
import dev.dasell.offer.data.entity.TradeOffer;
import dev.dasell.offer.data.enums.OfferCancelReason;
import dev.dasell.offer.data.enums.OfferStatus;
import dev.dasell.offer.data.exception.ChatRoomForbiddenException;
import dev.dasell.offer.data.exception.ChatRoomNotFoundException;
import dev.dasell.offer.data.exception.ListingNotAvailableException;
import dev.dasell.offer.data.exception.OfferNotFoundException;
import dev.dasell.offer.data.exception.OfferNotPendingException;
import dev.dasell.offer.data.exception.OfferOwnListingException;
import dev.dasell.offer.data.exception.OfferSelfActionException;
import dev.dasell.offer.data.exception.TradeDateInvalidException;
import dev.dasell.offer.data.repository.ChatRoomRepository;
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
 * - 첫 연락은 제안이다. 구매자가 가격·거래일·장소를 보내면 채팅방이 생긴다
 * - 이후 두 사람 모두 역제안할 수 있고, 방의 대기 제안은 하나라 이전 것은 REPLACED
 * - 수락은 제안을 받은 쪽만. 매물 예약과 제안 수락은 한 트랜잭션의 조건부 UPDATE 두 개
 */
@Service
@RequiredArgsConstructor
public class OfferService {
    static final int MAX_DAYS_AHEAD = 14;
    static final Duration PAYMENT_WINDOW = Duration.ofHours(24);

    private final ChatRoomRepository chatRoomRepository;
    private final TradeOfferRepository offerRepository;
    private final ListingRepository listingRepository;
    private final EntityManager entityManager;
    private final Clock clock;

    @Transactional
    public GlobalResponse<OfferResponseDto> firstContact(Long buyerId, Long listingId, OfferRequestDto request) {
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
        return GlobalResponse.ok(propose(room, buyerId, request));
    }

    @Transactional
    public GlobalResponse<OfferResponseDto> counter(Long userId, Long roomId, OfferRequestDto request) {
        ChatRoom room = participantRoom(userId, roomId);
        Listing listing = listingRepository.findByIdAndDeletedAtIsNull(room.getListingId())
                .orElseThrow(ListingNotFoundException::new);
        if (listing.getStatus() != ListingStatus.ON_SALE) {
            throw new ListingNotAvailableException();
        }
        return GlobalResponse.ok(propose(room, userId, request));
    }

    @Transactional(readOnly = true)
    public GlobalResponse<List<OfferResponseDto>> history(Long userId, Long roomId) {
        participantRoom(userId, roomId);
        return GlobalResponse.ok(offerRepository.findByChatRoomIdOrderByIdDesc(roomId).stream()
                .map(OfferResponseDto::from).toList());
    }

    /**
     * 수락 = 예약. 1) 매물 ON_SALE → RESERVED 2) 제안 PROPOSED → AGREED 3) 같은 매물의 다른 대기 제안 취소.
     * 1이 0행이면 이미 다른 사람이 예약했고, 2가 0행이면 그 사이 제안이 바뀌었다. 둘 다 예외로 전체 롤백한다.
     * 마지막 안전장치는 DB의 매물당 AGREED 하나 부분 UNIQUE 인덱스(uq_trade_offer_agreed).
     */
    @Transactional
    public GlobalResponse<OfferResponseDto> accept(Long userId, Long offerId) {
        TradeOffer offer = respondableOffer(userId, offerId);
        Instant now = clock.instant();
        validateTradeDate(offer.getTradeDate());
        if (listingRepository.reserveIfOnSale(offer.getListingId(), offer.getBuyerId()) == 0) {
            throw new ListingNotAvailableException();
        }
        if (offerRepository.agree(offerId, now, paymentDueAt(now, offer.getTradeDate())) == 0) {
            throw new OfferNotPendingException();
        }
        offerRepository.cancelOthers(offer.getListingId(), offerId);
        return GlobalResponse.ok(OfferResponseDto.from(reload(offerId)));
    }

    @Transactional
    public GlobalResponse<OfferResponseDto> reject(Long userId, Long offerId) {
        respondableOffer(userId, offerId);
        return cancel(offerId, OfferCancelReason.REJECTED);
    }

    @Transactional
    public GlobalResponse<OfferResponseDto> withdraw(Long userId, Long offerId) {
        TradeOffer offer = offerRepository.findById(offerId).orElseThrow(OfferNotFoundException::new);
        if (!offer.getProposedBy().equals(userId)) {
            throw new ChatRoomForbiddenException();
        }
        return cancel(offerId, OfferCancelReason.WITHDRAWN);
    }

    /** 결제 기한 = 수락 후 24시간과 거래일이 끝나는 시각(다음 날 00:00 KST) 중 빠른 쪽. */
    static Instant paymentDueAt(Instant agreedAt, LocalDate tradeDate) {
        Instant endOfTradeDate = tradeDate.plusDays(1).atStartOfDay(TimeConfiguration.KST).toInstant();
        Instant window = agreedAt.plus(PAYMENT_WINDOW);
        return window.isBefore(endOfTradeDate) ? window : endOfTradeDate;
    }

    private OfferResponseDto propose(ChatRoom room, Long proposedBy, OfferRequestDto request) {
        validateTradeDate(request.tradeDate());
        offerRepository.replacePending(room.getId());
        TradeOffer saved = offerRepository.saveAndFlush(
                TradeOffer.propose(room, proposedBy, request.price(), request.tradeDate(), request.place()));
        entityManager.refresh(saved);
        return OfferResponseDto.from(saved);
    }

    private GlobalResponse<OfferResponseDto> cancel(Long offerId, OfferCancelReason reason) {
        if (offerRepository.cancelPending(offerId, reason.name()) == 0) {
            throw new OfferNotPendingException();
        }
        return GlobalResponse.ok(OfferResponseDto.from(reload(offerId)));
    }

    /** 제안을 받은 쪽(채팅방 참여자이고 제안자가 아닌 사람)만 수락·거절할 수 있다. */
    private TradeOffer respondableOffer(Long userId, Long offerId) {
        TradeOffer offer = offerRepository.findById(offerId).orElseThrow(OfferNotFoundException::new);
        if (!offer.getSellerId().equals(userId) && !offer.getBuyerId().equals(userId)) {
            throw new ChatRoomForbiddenException();
        }
        if (offer.getProposedBy().equals(userId)) {
            throw new OfferSelfActionException();
        }
        if (offer.getStatus() != OfferStatus.PROPOSED) {
            throw new OfferNotPendingException();
        }
        return offer;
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

    private TradeOffer reload(Long offerId) {
        return offerRepository.findById(offerId).orElseThrow(OfferNotFoundException::new);
    }
}
