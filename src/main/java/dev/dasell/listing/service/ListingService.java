package dev.dasell.listing.service;

import dev.dasell.common.response.GlobalResponse;
import dev.dasell.listing.data.dto.request.ListingCreateRequestDto;
import dev.dasell.listing.data.dto.response.ListingPageResponseDto;
import dev.dasell.listing.data.dto.response.ListingResponseDto;
import dev.dasell.listing.data.dto.response.ListingSummaryDto;
import dev.dasell.listing.data.entity.Listing;
import dev.dasell.listing.data.enums.ListingStatus;
import dev.dasell.listing.data.exception.CategoryNotFoundException;
import dev.dasell.listing.data.exception.ListingForbiddenException;
import dev.dasell.listing.data.exception.ListingNotFoundException;
import dev.dasell.listing.data.exception.ListingNotOnSaleException;
import dev.dasell.listing.data.repository.ListingQueryRepository;
import dev.dasell.listing.data.repository.ListingRepository;
import dev.dasell.listing.data.repository.ListingSearchCondition;
import dev.dasell.user.data.entity.User;
import dev.dasell.user.data.exception.RegionRequiredException;
import dev.dasell.user.data.exception.UserNotFoundException;
import dev.dasell.user.data.repository.UserRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ListingService {
    /** 기본 목록에는 거래가 끝난 매물(SOLD, CLOSED)을 빼고 예약중까지 보여준다. */
    private static final Set<ListingStatus> VISIBLE = EnumSet.of(
            ListingStatus.ON_SALE, ListingStatus.RESERVED, ListingStatus.PAYING, ListingStatus.IN_TRADE);

    private final ListingRepository listingRepository;
    private final ListingQueryRepository listingQueryRepository;
    private final UserRepository userRepository;
    private final EntityManager entityManager;

    @Transactional
    public GlobalResponse<ListingResponseDto> create(Long sellerId, ListingCreateRequestDto request) {
        User seller = regionSetUser(sellerId);
        if (!listingRepository.categoryExists(request.categoryId())) {
            throw new CategoryNotFoundException();
        }
        Listing saved = listingRepository.saveAndFlush(Listing.fixed(seller.getId(), request.categoryId(),
                request.title(), request.description(), request.price(), seller.getRegionName(), seller.getLocation()));
        // created_at은 DB 기본값이라 refresh로 다시 읽어서 돌려준다
        entityManager.refresh(saved);
        return GlobalResponse.ok(ListingResponseDto.from(saved));
    }

    @Transactional(readOnly = true)
    public GlobalResponse<ListingResponseDto> get(Long id) {
        return GlobalResponse.ok(ListingResponseDto.from(
                listingRepository.findByIdAndDeletedAtIsNull(id).orElseThrow(ListingNotFoundException::new)));
    }

    /** 내 동네 기준 반경 검색. size+1개를 읽어 다음 페이지가 있는지 판단한다. */
    @Transactional(readOnly = true)
    public GlobalResponse<ListingPageResponseDto> search(Long userId, int radiusKm, Long categoryId, Long minPrice,
                                                         Long maxPrice, boolean onSaleOnly, String q, Long cursor, int size) {
        User user = regionSetUser(userId);
        Set<ListingStatus> statuses = onSaleOnly ? EnumSet.of(ListingStatus.ON_SALE) : VISIBLE;
        List<Listing> rows = listingQueryRepository.search(new ListingSearchCondition(
                user.getLocation().getX(), user.getLocation().getY(), radiusKm * 1000,
                categoryId, minPrice, maxPrice, statuses, keyword(q), cursor, size + 1));
        boolean hasNext = rows.size() > size;
        List<Listing> page = hasNext ? rows.subList(0, size) : rows;
        Long nextCursor = hasNext ? page.get(page.size() - 1).getId() : null;
        return GlobalResponse.ok(new ListingPageResponseDto(page.stream().map(ListingSummaryDto::from).toList(), nextCursor));
    }

    /** 앞뒤 공백을 떼고, 비면 검색어 없음으로 본다 */
    private static String keyword(String q) {
        if (q == null) {
            return null;
        }
        String trimmed = q.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** 0행이면 왜 실패했는지 다시 읽어서 구분한다. 실패 사유 조회는 판정이 아니라 응답 코드 선택용이다. */
    @Transactional
    public GlobalResponse<Void> delete(Long userId, Long id) {
        if (listingRepository.softDeleteIfOnSale(id, userId) == 1) {
            return GlobalResponse.ok();
        }
        Listing listing = listingRepository.findByIdAndDeletedAtIsNull(id).orElseThrow(ListingNotFoundException::new);
        if (!listing.getSellerId().equals(userId)) {
            throw new ListingForbiddenException();
        }
        throw new ListingNotOnSaleException();
    }

    private User regionSetUser(Long userId) {
        User user = userRepository.findById(userId).orElseThrow(UserNotFoundException::new);
        if (user.getLocation() == null) {
            throw new RegionRequiredException();
        }
        return user;
    }
}
