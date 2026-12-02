-- UnveilPDF 스키마 (MariaDB)
-- 원본 DB 가 저장소에 없어, 애플리케이션 매퍼(mappers/unveilPdfMapper.xml)가 쓰는 테이블 · 컬럼을 기준으로 작성했다.

CREATE TABLE IF NOT EXISTS `user` (
    userSeq    INT          NOT NULL AUTO_INCREMENT PRIMARY KEY,
    userId     VARCHAR(50)  NOT NULL UNIQUE,
    userPwd    VARCHAR(100) NOT NULL,          -- BCrypt 해시 (60자)
    userName   VARCHAR(50)  NOT NULL,
    userAut    VARCHAR(20),
    createDt   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    mdfDt      DATETIME
) DEFAULT CHARSET = utf8mb4;

-- 프로젝트 : userVisibility 는 열람 가능한 사용자 아이디 목록(쉼표 구분)
CREATE TABLE IF NOT EXISTS project (
    projectId       INT          NOT NULL AUTO_INCREMENT PRIMARY KEY,
    userSeq         INT          NOT NULL,
    projectName     VARCHAR(200) NOT NULL,
    isPublic        VARCHAR(10),
    userVisibility  VARCHAR(1000),
    FOREIGN KEY (userSeq) REFERENCES `user` (userSeq)
) DEFAULT CHARSET = utf8mb4;

-- 업로드한 PDF : status = PENDING · PROCESSING · DONE · FAILED, fileType = text · image · mixed
CREATE TABLE IF NOT EXISTS pdf_file (
    pdfId      INT          NOT NULL AUTO_INCREMENT PRIMARY KEY,
    userSeq    INT          NOT NULL,
    projectId  INT          NOT NULL,
    fileName   VARCHAR(255) NOT NULL,
    filePath   VARCHAR(500) NOT NULL,
    fileType   VARCHAR(10),
    status     VARCHAR(20)  NOT NULL,
    uploadDt   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (userSeq) REFERENCES `user` (userSeq),
    FOREIGN KEY (projectId) REFERENCES project (projectId)
) DEFAULT CHARSET = utf8mb4;

-- 페이지별 추출 텍스트
CREATE TABLE IF NOT EXISTS ocr_result (
    ocrId    INT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    pdfId    INT      NOT NULL,
    pageNo   INT      NOT NULL,
    ocrText  LONGTEXT,
    FOREIGN KEY (pdfId) REFERENCES pdf_file (pdfId),
    UNIQUE KEY uk_ocr_result_page (pdfId, pageNo)
) DEFAULT CHARSET = utf8mb4;
