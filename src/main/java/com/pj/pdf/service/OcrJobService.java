package com.pj.pdf.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pj.pdf.vo.UnveilPdfVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.context.ServletContextAware;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.ServletContext;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * PDF 텍스트 추출 작업 큐.
 * 업로드 요청은 작업을 등록하고 바로 응답하며, 추출(텍스트 레이어 · OCR)은 여기서 백그라운드로 처리한다.
 * 화면은 pdf_file.status(PENDING → PROCESSING → DONE / FAILED)를 조회해 진행 상황을 확인한다.
 */
@Service
public class OcrJobService implements ServletContextAware, InitializingBean, DisposableBean {

    private static final Logger logger = LoggerFactory.getLogger(OcrJobService.class);
    private static final String SCRIPT_PATH = "/resources/python/pdf_extract.py";

    /** OCR 은 CPU 를 많이 써서 동시에 처리할 문서 수를 제한한다 */
    private static final int WORKERS = 2;

    @Autowired
    private UnveilPdfService unveilPdfService;

    @Value("${UNVEIL_PYTHON:python}")
    private String pythonCommand;

    @Value("${UNVEIL_OCR_TIMEOUT_SEC:300}")
    private long timeoutSeconds;

    @Value("${UNVEIL_UPLOAD_DIR:./uploads}")
    private String uploadDir;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private ServletContext servletContext;
    private ExecutorService executor;

    @Override
    public void setServletContext(ServletContext servletContext) {
        this.servletContext = servletContext;
    }

    @Override
    public void afterPropertiesSet() {
        executor = Executors.newFixedThreadPool(WORKERS);
    }

    /** 서버 종료 시 작업 스레드 정리 (Java 11 에는 javax.annotation 이 없어 Spring 수명주기 인터페이스 사용) */
    @Override
    public void destroy() {
        executor.shutdownNow();
    }

    /** 업로드 파일을 업로드 폴더에 고유 이름으로 보관한다 (원본 파일명은 DB 에만 기록) */
    public File store(MultipartFile file) throws IOException {
        Path dir = Paths.get(uploadDir).toAbsolutePath();
        Files.createDirectories(dir);
        Path stored = dir.resolve(UUID.randomUUID() + ".pdf");
        file.transferTo(stored.toFile());
        return stored.toFile();
    }

    /** 작업 등록. 즉시 반환한다 */
    public void submit(int pdfId, File pdf) {
        executor.submit(() -> process(pdfId, pdf));
    }

    void process(int pdfId, File pdf) {
        unveilPdfService.updatePdfStatus(pdfId, OcrStatus.PROCESSING);
        try {
            JsonNode result = runExtractor(pdf);

            List<UnveilPdfVO> pages = new ArrayList<>();
            for (JsonNode node : result.path("pages")) {
                UnveilPdfVO page = new UnveilPdfVO();
                page.setPageNo(node.path("page").asInt());
                page.setOcrText(node.path("text").asText(""));
                pages.add(page);
            }
            unveilPdfService.saveExtractResult(pdfId, result.path("fileType").asText(null), pages);
            logger.info("PDF 추출 완료 : pdfId={}, 유형={}, 페이지={}", pdfId, result.path("fileType").asText(), pages.size());
        } catch (Exception e) {
            logger.error("PDF 추출 실패 : pdfId={}", pdfId, e);
            unveilPdfService.updatePdfStatus(pdfId, OcrStatus.FAILED);
        }
    }

    /** pdf_extract.py 실행 → 표준출력 JSON. 제한 시간을 넘기면 프로세스를 종료하고 실패 처리 */
    private JsonNode runExtractor(File pdf) throws IOException, InterruptedException {
        String script = servletContext.getRealPath(SCRIPT_PATH);
        if (script == null) {
            throw new IllegalStateException("추출 스크립트를 찾을 수 없습니다: " + SCRIPT_PATH);
        }

        File stdout = File.createTempFile("pdf_extract_", ".json");
        File stderr = File.createTempFile("pdf_extract_", ".log");
        try {
            ProcessBuilder pb = new ProcessBuilder(pythonCommand, script, pdf.getAbsolutePath());
            pb.environment().put("PYTHONIOENCODING", "utf-8");
            // 출력을 파일로 받아 파이프 버퍼가 차서 멈추는 일을 막는다
            pb.redirectOutput(stdout);
            pb.redirectError(stderr);
            Process process = pb.start();

            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException("제한 시간(" + timeoutSeconds + "초) 초과");
            }
            if (process.exitValue() != 0) {
                throw new IllegalStateException("추출 스크립트 오류 (종료 코드 " + process.exitValue() + ") : "
                        + new String(Files.readAllBytes(stderr.toPath()), StandardCharsets.UTF_8).trim());
            }
            try (InputStream in = Files.newInputStream(stdout.toPath())) {
                return objectMapper.readTree(in);
            }
        } finally {
            Files.deleteIfExists(stdout.toPath());
            Files.deleteIfExists(stderr.toPath());
        }
    }
}
