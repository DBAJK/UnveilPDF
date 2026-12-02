"""pdf_extract 테스트 : python -m pytest src/main/webapp/resources/python"""
import shutil

import pymupdf as fitz
import pytest

import pdf_extract


def _make_pdf(path, page_texts):
    """page_texts 의 각 항목이 한 페이지. 빈 문자열이면 텍스트 레이어 없는 페이지(스캔본 대용)."""
    doc = fitz.open()
    for text in page_texts:
        page = doc.new_page()
        if text:
            page.insert_text((72, 72), text)
        else:
            page.draw_rect(fitz.Rect(72, 72, 200, 200), fill=(0, 0, 0))
    doc.save(path)
    doc.close()


def test_텍스트_PDF_는_OCR_없이_추출한다(tmp_path):
    pdf = tmp_path / "text.pdf"
    _make_pdf(pdf, ["This is a text based PDF page one.", "Second page has its own text layer."])

    calls = []
    result = pdf_extract.extract(str(pdf), ocr=lambda page: calls.append(page) or "")

    assert result["fileType"] == "text"
    assert [p["method"] for p in result["pages"]] == ["text", "text"]
    assert "page one" in result["pages"][0]["text"]
    assert calls == []


def test_텍스트_레이어가_없는_페이지만_OCR_한다(tmp_path):
    pdf = tmp_path / "mixed.pdf"
    _make_pdf(pdf, ["This page already has enough text to skip OCR.", ""])

    result = pdf_extract.extract(str(pdf), ocr=lambda page: "  ocr text  ")

    assert result["fileType"] == "mixed"
    assert [p["method"] for p in result["pages"]] == ["text", "ocr"]
    assert result["pages"][1]["text"] == "ocr text"


def test_전부_스캔본이면_image(tmp_path):
    pdf = tmp_path / "scan.pdf"
    _make_pdf(pdf, ["", ""])

    result = pdf_extract.extract(str(pdf), ocr=lambda page: "x")

    assert result["fileType"] == "image"
    assert [p["page"] for p in result["pages"]] == [1, 2]


def test_인자가_없거나_파일이_없으면_종료코드_1(tmp_path):
    assert pdf_extract.main(["pdf_extract.py"]) == 1
    assert pdf_extract.main(["pdf_extract.py", str(tmp_path / "none.pdf")]) == 1


@pytest.mark.skipif(shutil.which("tesseract") is None, reason="Tesseract 미설치")
def test_실제_스캔_페이지를_OCR_한다(tmp_path):
    # 텍스트 페이지를 이미지로 렌더링해 다시 넣어 '스캔본'을 만든다 (텍스트 레이어 없음)
    source = fitz.open()
    page = source.new_page(width=600, height=200)
    page.insert_text((40, 120), "Invoice Total 12500", fontsize=40)
    pix = page.get_pixmap(dpi=200)

    scan = fitz.open()
    scan_page = scan.new_page(width=600, height=200)
    scan_page.insert_image(scan_page.rect, stream=pix.tobytes("png"))
    pdf = tmp_path / "scan_real.pdf"
    scan.save(pdf)

    result = pdf_extract.extract(str(pdf))

    assert result["fileType"] == "image"
    assert result["pages"][0]["method"] == "ocr"
    assert "Invoice" in result["pages"][0]["text"]
    assert "12500" in result["pages"][0]["text"]
