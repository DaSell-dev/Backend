-- 매물 제목 부분 검색. '키보드'의 일부('키보', '보드')로도 찾도록 trigram GIN 인덱스를 둔다.
-- ILIKE '%검색어%'는 B-tree 인덱스를 못 쓴다. gin_trgm_ops는 LIKE/ILIKE를 인덱스로 처리한다.
-- 한계: 검색어가 2글자 이하면 trigram을 못 뽑는다. 이때는 코드에서 이 인덱스를 피한다 (ListingConditions.titleContains, docs/records 2번)
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- 부분 인덱스(WHERE deleted_at IS NULL)로 만들면 계획기가 이 인덱스를 '삭제 안 됨' 조건을 거르는 데 쓰려고 전체를 훑는다 (docs/records 2번).
-- 삭제된 매물은 적어서 부분 인덱스로 아끼는 용량도 작다
CREATE INDEX idx_listing_title_trgm ON listing USING GIN (title gin_trgm_ops);
