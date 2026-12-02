# UnveilPDF

> PDF를 올리면 페이지별 텍스트를 추출해 원본 페이지와 나란히 보여주는 문서 텍스트화 웹 서비스.
> 텍스트가 들어 있는 페이지는 바로 꺼내고, 스캔 페이지만 OCR 한다.

<!-- TODO: 업로드 → 처리 상태 → 결과(페이지 이미지 + 텍스트) 흐름 GIF -->

## 개요

| 항목 | 내용 |
|---|---|
| 기간 | 2025.07.14 ~ 2025.08.01 (리팩토링 2026.12) |
| 인원 | 1인 (기획 · DB 설계 · 백엔드 · 화면 · 추출기) |
| 배경 | 실무(공공 SI)에서 다룬 스캔 문서 OCR 연계를 개인 프로젝트로 직접 구현 |

## 기술 스택

| 구분 | 기술 |
|---|---|
| Backend | Java 11, Spring MVC 5.3, MyBatis 3.5, Spring Security Crypto (BCrypt) |
| View | JSP, JSTL, jQuery |
| DB | MariaDB |
| 추출기 | Python, PyMuPDF, Tesseract (pytesseract, 한 · 영) |
| 페이지 렌더링 | Apache PDFBox |
| WAS · Build | Tomcat, Maven |

## 주요 기능

- **프로젝트**: 문서를 프로젝트 단위로 묶고, 열람할 사용자를 지정
- **PDF 업로드 · 추출**: 업로드 즉시 응답, 처리 상태(대기 → 처리 중 → 완료 / 실패)를 화면에서 확인
- **페이지별 추출 방식 선택**: 텍스트 레이어가 있는 페이지는 직접 추출, 스캔 페이지만 OCR (문서 유형 text · image · mixed 기록)
- **결과 조회**: 업로드한 PDF의 각 페이지 이미지와 추출 텍스트를 나란히 표시
- **회원**: 가입 · 로그인 · 내 정보 수정

## 아키텍처

```
[브라우저] ──업로드──▶ [Spring MVC]
    │                  ├─ 파일 저장 (업로드 폴더, UUID 이름)
    │                  ├─ pdf_file 등록 (status = PENDING) → 202 응답
    │                  └─ OcrJobService (작업 큐 · 동시 2건)
    │                         │  python pdf_extract.py <pdf>
    │                         ▼
    │                  [Python 추출기] 페이지마다
    │                         ├─ 텍스트 레이어 있음 → PyMuPDF 로 추출
    │                         └─ 없음 → 렌더링 후 Tesseract OCR
    │                         ▼  JSON (fileType, pages[])
    │                  ocr_result 저장 + status = DONE (한 트랜잭션)
    │
    └──2초마다 상태 조회──▶ GET /ocr/status ──완료──▶ 결과 화면 (PDFBox 페이지 이미지 + 텍스트)
```

```
src/main/java/com/pj/pdf
 ├─ controller   # 화면 · 업로드 · 상태 조회 · 페이지 이미지
 ├─ service      # UnveilPdfService, OcrJobService(작업 큐), OcrStatus
 ├─ dao          # MyBatis Mapper 인터페이스
 └─ vo
src/main/resources/mappers          # MyBatis XML
src/main/webapp/resources/python    # pdf_extract.py · 테스트 · requirements.txt
sql/schema.sql                      # DB 스키마
```

## 기술적 의사결정

| 결정 | 내용 |
|---|---|
| 페이지 단위 추출 방식 선택 | 텍스트 레이어가 충분한 페이지(20자 이상)는 직접 추출하고 나머지만 OCR. 디지털 문서와 스캔본이 섞인 PDF 도 페이지별로 처리 |
| 업로드와 처리 분리 | OCR 은 수 초 ~ 수 분이 걸려 요청 스레드에서 돌리지 않음. 작업 큐에 넣고 상태를 DB 에 기록, 화면은 상태를 조회 |
| 동시 처리 제한 · 제한 시간 | OCR 이 CPU 를 많이 써서 동시 2건으로 제한, 문서당 제한 시간(기본 300초)을 넘기면 프로세스 종료 후 실패 처리 |
| Java ↔ Python 연계 | 추출기는 JSON 한 덩어리를 표준출력으로 내고, Java 는 출력을 파일로 받아 파이프 버퍼 정체 없이 읽음 |
| 결과 저장 원자성 | 페이지별 결과 저장과 완료 처리를 한 트랜잭션으로 묶어 일부 페이지만 남지 않게 함 |

**측정**: 10쪽 텍스트 PDF 기준 전 페이지 OCR 13.1초 → 텍스트 레이어 추출 0.01초 (300dpi, 작업 환경 1회 측정)

## 리팩토링 내역

- 페이지별 텍스트 레이어 우선 추출 · 스캔 페이지만 OCR 로 변경 (만들어 두고 연결하지 않았던 PDF 유형 판별을 통합)
- OCR 을 요청 안 동기 처리에서 백그라운드 작업 + 상태 조회로 분리, 제한 시간 · 동시 처리 수 설정
- `MAX(pdfId)` 재조회로 동시 업로드 시 다른 파일에 결과가 붙던 문제 → 생성 키 사용
- 업로드 파일을 임시 폴더 대신 설정한 폴더에 보관, 상태 · 이미지 조회는 업로드한 본인만
- 결과 화면의 발표용 고정 이미지를 실제 PDF 페이지 렌더링으로 교체
- 추출 텍스트를 이스케이프해 출력 (PDF 내용에 포함된 스크립트가 실행되던 XSS 수정)
- 비밀번호 BCrypt 적용, 회원정보 수정 · 프로젝트 소유자를 세션 사용자 기준으로 수정
- DB 접속 정보 · Python · Tesseract 경로를 환경변수 / `app.properties` 로 분리, 컴포넌트 스캔 중복 제거
- 커밋 기록에서 로컬 파일 경로 · DB 접속 정보 제거, DB 스키마 · 추출기 테스트 · CI 추가

## 실행 방법

```bash
# 1. DB (MariaDB)
mysql -u <user> -p -e "CREATE DATABASE unveilpdf DEFAULT CHARACTER SET utf8mb4"
mysql -u <user> -p unveilpdf < sql/schema.sql

# 2. 추출기 : Tesseract(한국어 데이터 포함) 설치 후
pip install -r src/main/webapp/resources/python/requirements.txt

# 3. 설정 : 예시 파일을 복사해 값 입력 (또는 같은 이름의 환경변수)
cp src/main/resources/app.properties.example src/main/resources/app.properties

# 4. 빌드 · 배포
mvn clean package      # target/mvc_test.war → Tomcat
```

## 테스트

```bash
python -m pytest src/main/webapp/resources/python   # 추출기 (Tesseract 가 있으면 실제 OCR 포함)
```

GitHub Actions 가 PR · master 푸시마다 Maven 빌드, 추출기 테스트(Tesseract 설치), MariaDB 스키마 적용을 실행한다.
