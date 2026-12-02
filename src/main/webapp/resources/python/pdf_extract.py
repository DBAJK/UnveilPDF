"""PDF 텍스트 추출기.

페이지마다 텍스트 레이어가 있으면 그대로 꺼내고(빠름), 없을 때만 이미지로 렌더링해 OCR 한다(느림).
결과는 표준출력에 JSON 한 덩어리로 낸다. Spring 의 OCR 작업이 이 JSON 을 읽어 DB 에 저장한다.

    python pdf_extract.py <pdf 경로>

출력
    {"fileType": "text" | "image" | "mixed",
     "pages": [{"page": 1, "method": "text" | "ocr", "text": "..."}, ...]}

종료 코드 : 0 성공 · 1 실패 (오류 내용은 표준오류)
"""
import io
import json
import os
import sys

import pymupdf as fitz  # PyMuPDF
import pytesseract
from PIL import Image

# 이보다 짧은 텍스트 레이어는 스캔본의 잡음(쪽번호 등)으로 보고 OCR 한다
MIN_TEXT_CHARS = 20
OCR_DPI = 300
OCR_LANG = "kor+eng"


def _ocr_page(page):
    pix = page.get_pixmap(dpi=OCR_DPI)
    image = Image.open(io.BytesIO(pix.tobytes("png")))
    return pytesseract.image_to_string(image, lang=OCR_LANG)


def extract(pdf_path, ocr=_ocr_page):
    """페이지별로 텍스트 레이어 → 없으면 OCR. ocr 인자는 테스트에서 교체하기 위한 것."""
    pages = []
    with fitz.open(pdf_path) as doc:
        for index, page in enumerate(doc, start=1):
            text = page.get_text("text").strip()
            if len(text) >= MIN_TEXT_CHARS:
                pages.append({"page": index, "method": "text", "text": text})
            else:
                pages.append({"page": index, "method": "ocr", "text": ocr(page).strip()})

    methods = {p["method"] for p in pages}
    if methods == {"text"}:
        file_type = "text"
    elif methods == {"ocr"}:
        file_type = "image"
    else:
        file_type = "mixed"
    return {"fileType": file_type, "pages": pages}


def main(argv):
    if len(argv) != 2:
        print("사용법: python pdf_extract.py <pdf 경로>", file=sys.stderr)
        return 1
    if not os.path.isfile(argv[1]):
        print(f"파일이 없습니다: {argv[1]}", file=sys.stderr)
        return 1

    tesseract_cmd = os.environ.get("TESSERACT_CMD")
    if tesseract_cmd:
        pytesseract.pytesseract.tesseract_cmd = tesseract_cmd

    try:
        result = extract(argv[1])
    except Exception as e:  # 손상된 PDF · OCR 엔진 오류 등
        print(f"추출 실패: {e}", file=sys.stderr)
        return 1

    sys.stdout.reconfigure(encoding="utf-8")
    print(json.dumps(result, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
