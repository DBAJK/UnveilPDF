<%--
  Created by IntelliJ IDEA.
  User: admin
  Date: 2025-07-28
  Time: 오후 4:52
  To change this template use File | Settings | File Templates.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core"%>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions"%>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt"%>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags"%>
<script src="https://code.jquery.com/jquery-3.4.1.js"></script>
<link href="/resources/css/ocrForm.css" rel="stylesheet" type="text/css">
<div class="container">
    <div class="ocr-content">
        <h1 class="title">PDF 판독</h1>

        <div class="ocr-section">
            <h2 class="ocr-title">OCR로 텍스트 인식</h2>
            <p class="dropzone" id="dropzone">
                PDF 파일을 끌어서 놓으면 OCR 기술을 사용하여 파일 안의 텍스트를 인식하고 검색 가능한 PDF를 만들 수 있습니다.
            </p>
            <input type="file" id="fileInput" accept=".pdf" style="display: none;">
        </div>
    </div>
</div>

<script>
    const dropzone = document.getElementById('dropzone');
    const fileInput = document.getElementById('fileInput');

    dropzone.addEventListener('click', () => {
        fileInput.click();
    });

    dropzone.addEventListener('dragover', (e) => {
        e.preventDefault();
        dropzone.classList.add('dragover');
    });

    dropzone.addEventListener('dragleave', () => {
        dropzone.classList.remove('dragover');
    });

    dropzone.addEventListener('drop', (e) => {
        e.preventDefault();
        dropzone.classList.remove('dragover');

        const files = e.dataTransfer.files;

        if (files.length > 1) {
            alert("한 개의 파일만 업로드할 수 있습니다.");
            return;
        }

        if (files.length > 0) {
            handleFile(files[0]);
        }
    });

    fileInput.addEventListener('change', (e) => {
        const files = e.target.files;

        if (files.length > 1) {
            alert("한 개의 파일만 선택할 수 있습니다.");
            fileInput.value = ""; // 선택 초기화
            return;
        }

        if (files.length > 0) {
            handleFile(files[0]);
        }
    });

    function handleFile(file) {
        const projectId = getQueryParam("projectId");

        if (file.type === 'application/pdf') {
            const formData = new FormData();
            formData.append("file", file);  // 여기서 인자로 받은 file 사용
            formData.append("projectId", projectId);

            $.ajax({
                url: "/ocr/upload",
                type: "POST",
                data: formData,
                contentType: false,
                processData: false,
                success: function (res) {
                    // 서버는 작업을 등록하고 바로 응답한다. 완료될 때까지 상태를 조회한다
                    showProgress("PDF를 분석하고 있습니다...");
                    pollStatus(res.pdfId);
                },
                error: function (xhr) {
                    const msg = xhr.responseJSON && xhr.responseJSON.message;
                    alert(msg || "업로드 중 오류가 발생했습니다.");
                }
            });
        } else {
            alert('PDF 파일만 업로드 가능합니다.');
        }
    }
    // 처리 상태 조회 : 2초마다, 최대 10분
    function pollStatus(pdfId, tries) {
        tries = tries || 0;
        if (tries > 300) {
            showProgress("처리가 오래 걸리고 있습니다. 잠시 후 프로젝트 목록에서 다시 확인해주세요.");
            return;
        }
        $.get("/ocr/status", { pdfId: pdfId })
            .done(function (res) {
                if (res.status === "DONE") {
                    window.location.href = "/?formType=pdfResult&pdfId=" + encodeURIComponent(pdfId);
                } else if (res.status === "FAILED") {
                    showProgress("");
                    alert("텍스트 추출에 실패했습니다. 파일을 확인해주세요.");
                } else {
                    const label = res.status === "PROCESSING" ? "텍스트를 추출하고 있습니다..." : "처리 대기 중입니다...";
                    showProgress(label);
                    setTimeout(function () { pollStatus(pdfId, tries + 1); }, 2000);
                }
            })
            .fail(function () {
                showProgress("");
                alert("처리 상태를 확인하지 못했습니다.");
            });
    }

    function showProgress(text) {
        let el = document.getElementById("ocrProgress");
        if (!el) {
            el = document.createElement("p");
            el.id = "ocrProgress";
            el.style.marginTop = "12px";
            fileInput.parentNode.appendChild(el);
        }
        el.textContent = text;
    }

    function getQueryParam(param) {
        const params = new URLSearchParams(window.location.search);
        return params.get(param);
    }
</script>
