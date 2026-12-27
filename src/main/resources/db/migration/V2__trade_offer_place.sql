-- 거래 제안에 만날 장소를 필수로 받는다 (정책 확정 2026-12-27)
ALTER TABLE trade_offer ADD COLUMN place VARCHAR(100) NOT NULL CHECK (length(trim(place)) > 0);
