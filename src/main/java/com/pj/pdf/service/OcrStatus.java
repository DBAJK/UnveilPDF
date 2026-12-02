package com.pj.pdf.service;

/** pdf_file.status 값. 업로드 → 대기 → 처리 중 → 완료 / 실패 */
public final class OcrStatus {
    public static final String PENDING = "PENDING";
    public static final String PROCESSING = "PROCESSING";
    public static final String DONE = "DONE";
    public static final String FAILED = "FAILED";

    private OcrStatus() {
    }
}
