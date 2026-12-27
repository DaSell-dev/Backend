# DaSell (다셀)

[![ci](https://github.com/DaSell-dev/Backend/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/DaSell-dev/Backend/actions/workflows/ci.yml)

다 sell, DaSell. 동네 중고거래 + 안전결제 백엔드. Java 21, Spring Boot 4, PostgreSQL + PostGIS, Redis, Kafka.

## 숫자로 확인한 것

- 한 매물에 수락 요청 100개가 동시에 몰리면: 조회 후 수정은 매물 50개 **전부 중복 예약**, 조건부 UPDATE는 **중복 0** ([측정 기록](docs/records/README.md))

## 실행

Docker를 켠 뒤:

    ./gradlew bootRun   # PostgreSQL 15432, Redis 16380, Kafka 19092를 자동으로 띄운다
    ./gradlew test      # Testcontainers로 따로 띄워서 테스트한다
    ./gradlew experiment # 방식별 전후 숫자를 다시 잰다

- Swagger: http://localhost:8080/swagger-ui/index.html
- 상태 확인: http://localhost:8080/actuator/health

## 문서

기획과 설계는 노션이 원본이다. DB 스키마는 `src/main/resources/db/migration`이 원본이다.
