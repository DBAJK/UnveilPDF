package com.pj.pdf.controller;

import com.pj.pdf.service.OcrJobService;
import com.pj.pdf.service.OcrStatus;
import com.pj.pdf.service.UnveilPdfService;
import com.pj.pdf.vo.UnveilPdfVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

@Controller
public class UnveilPdfController {
    @Autowired(required = false)
    UnveilPdfService unveilPdfService;
    @Autowired
    OcrJobService ocrJobService;
    private static final Logger logger = LoggerFactory.getLogger(UnveilPdfController.class);

    @GetMapping("/")
    public String index(@RequestParam(value = "formType", required = false) String formType, Model model) {
        if (formType == null) {
            formType = "mainForm"; // 기본값
        }
        model.addAttribute("formType", formType);
        return "indexForm"; // => indexForm.jsp 출력
    }
    // 별도 URL을 통한 접근도 허용하려면 redirect 사용 가능
    @GetMapping("/loginForm")
    public String loginRedirect() {
        return "redirect:/?formType=login";
    }

    @GetMapping("/joinForm")
    public String joinRedirect() {
        return "redirect:/?formType=join";
    }
    @GetMapping("/mainForm")
    public String mainRedirect() {
        return "redirect:/?formType=main";
    }
    @GetMapping("/pjRegist")
    public String pjRegistRedirect() {
        return "redirect:/?formType=pjRegist";
    }
    @GetMapping("/pjDetail")
    public String pjDetailRedirect() {
        return "redirect:/?formType=pjDetail";
    }
    @GetMapping("/ocrForm")
    public String ocrRedirect() {
        return "redirect:/?formType=ocrForm";
    }
    @GetMapping("/myPage")
    public String myPageRedirect() {
        return "redirect:/?formType=myPage";
    }
    @GetMapping("/pdfResult")
    public String pdfResultRedirect() {
        return "redirect:/?formType=pdfResult";
    }

    @GetMapping("/popup/userPopup")
    public String userPopup(Model model) {
        List<UnveilPdfVO> userList = unveilPdfService.getUserList();
        model.addAttribute("userList", userList);
        return "popup/userPopup";
    }

    // 회원가입
    @RequestMapping("/saveJoinForm")
    @ResponseBody
    public void saveJoinForm(UnveilPdfVO vo){
        try {
            unveilPdfService.saveJoinForm(vo);
        } catch (Exception e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }
    }

    // 회원가입 아이디 체크
    @RequestMapping("/idCheck")
    @ResponseBody
    public String idCheck(@RequestParam("userId") String userId){
        int cntChk=0;
        String cnt="0";
        try {
            cntChk = unveilPdfService.idCheck(userId);
            if(cntChk == 1){
                cnt = "1";
            }
        } catch (Exception e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }
        return cnt;
    }

    // 로그인 하기
    @RequestMapping(value = "/service/loginForm", produces = "text/plain; charset=UTF-8")
    @ResponseBody
    public String loginCheck(HttpServletRequest request, UnveilPdfVO vo) {
        String userName = "";
        vo.setUserId(request.getParameter("userId"));
        UnveilPdfVO userChk = unveilPdfService.login(vo.getUserId(), request.getParameter("userPwd"));

        if(userChk != null){
            HttpSession session = request.getSession();
            userName = userChk.getUserName();
            session.setAttribute("userId", vo.getUserId());
            session.setAttribute("userName", userName);
            session.setAttribute("userSeq", userChk.getUserSeq());
            return userName; // 로그인 성공
        }
        return "";
    }


    //로그아웃
    @GetMapping("/logout")
    public String logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false); // 존재하는 세션만 가져옴
        if (session != null) {
            session.invalidate(); // 세션 무효화
        }
        return "redirect:/mainForm"; // 로그아웃 후 메인으로 이동
    }

    // 내 정보 조회
    @GetMapping("/myPageInfo")
    @ResponseBody
    public Map<String, Object> myPageInfo(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Map<String, Object> map = new HashMap<>();
        if (session != null && session.getAttribute("userId") != null){
            String userId = (String) session.getAttribute("userId");
            UnveilPdfVO user = unveilPdfService.findUserById(userId);  // DAO 통해 정보 조회
            map.put("status", "success");
            map.put("userId", user.getUserId());
            map.put("userName", user.getUserName());
        } else {
            map.put("status", "fail");
            map.put("message", "로그인 정보가 없습니다.");
        }
        return map;
    }

    // 정보 수정
    @RequestMapping("/updateUsersInfo")
    @ResponseBody
    public void updateUsersInfo(HttpServletRequest request, UnveilPdfVO vo){
        HttpSession session = request.getSession(false);
        // 수정 대상은 요청 파라미터가 아니라 로그인한 본인(세션)으로 정한다
        String userId = session == null ? null : (String) session.getAttribute("userId");
        if (userId == null) {
            return;
        }
        try {
            vo.setUserId(userId);
            vo.setUserPwd(request.getParameter("userPwd"));
            vo.setUserName(request.getParameter("userName"));
            unveilPdfService.updateUser(vo);
            session.setAttribute("userName", request.getParameter("userName"));
        } catch (Exception e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }
    }

    // 프로젝트 저장
    @RequestMapping("/savePjForm")
    @ResponseBody
    public void savePjForm(HttpSession session, UnveilPdfVO vo){
        Integer userSeq = (Integer) session.getAttribute("userSeq");
        if (userSeq == null) {
            return;
        }
        try {
            vo.setUserSeq(userSeq); // 기존에는 소유자가 1번 사용자로 고정되어 있었다
            unveilPdfService.savePjForm(vo);
        } catch (Exception e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }
    }
    // 프로젝트 조회
    @GetMapping("/service/getProjectList")
    public String getProjectList(HttpSession session, UnveilPdfVO vo, Model model) {
        String userId = (String) session.getAttribute("userId");
        if (userId != null) {
            vo.setUserId(userId); // 세션 값이 있을 때만 설정
        }
        List<UnveilPdfVO> projectList = unveilPdfService.getProjectList(vo);
        model.addAttribute("projectList", projectList);

        return "/mainForm";
    }

    @GetMapping("/service/getPjDtlList")
    public String getPjDtlList(@RequestParam("projectId") int projectId,
                               @RequestParam("projectName") String projectName,
                               Model model) {
        List<UnveilPdfVO> pdfList = unveilPdfService.getProjectById(projectId);
        model.addAttribute("pdfList", pdfList);
        model.addAttribute("projectName", projectName);
        return "/pjDetail";
    }
    @GetMapping("/service/getPdfResult")
    public String getPdfResult(@RequestParam("pdfId") int pdfId, Model model) {
        // PDF 정보 조회
        List<UnveilPdfVO> pdfData = unveilPdfService.getPdfResultData(pdfId);
        model.addAttribute("pdfId", pdfId);
        model.addAttribute("pdfData", pdfData);
        return "/pdfResult";
    }

    // PDF 업로드 : 파일을 저장하고 추출 작업을 등록한 뒤 바로 응답한다 (처리는 OcrJobService 가 백그라운드로)
    @PostMapping("/ocr/upload")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> handleUpload(HttpSession session, UnveilPdfVO vo,
                                                            @RequestParam("file") MultipartFile file) {
        Map<String, Object> response = new HashMap<>();
        Integer userSeq = (Integer) session.getAttribute("userSeq");
        if (userSeq == null) {
            response.put("status", "fail");
            response.put("message", "로그인이 필요합니다.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
        }
        String originalName = file.getOriginalFilename();
        if (file.isEmpty() || originalName == null || !originalName.toLowerCase().endsWith(".pdf")) {
            response.put("status", "fail");
            response.put("message", "PDF 파일만 업로드할 수 있습니다.");
            return ResponseEntity.badRequest().body(response);
        }

        try {
            File stored = ocrJobService.store(file);

            vo.setUserSeq(userSeq);
            vo.setFileName(originalName);
            vo.setFilePath(stored.getAbsolutePath());
            vo.setFileType(null);               // 추출 후 text · image · mixed 로 채워진다
            vo.setStatus(OcrStatus.PENDING);
            unveilPdfService.insertPdfFile(vo); // useGeneratedKeys 로 pdfId 가 채워진다

            ocrJobService.submit(vo.getPdfId(), stored);

            response.put("status", "accepted");
            response.put("pdfId", vo.getPdfId());
            return ResponseEntity.accepted().body(response);
        } catch (Exception e) {
            logger.error("PDF 업로드 처리 중 예외 발생", e);
            response.put("status", "fail");
            response.put("message", "업로드에 실패했습니다.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    // 처리 상태 조회 (화면이 완료될 때까지 주기적으로 호출)
    @GetMapping("/ocr/status")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> ocrStatus(HttpSession session, @RequestParam("pdfId") int pdfId) {
        UnveilPdfVO pdf = findOwnPdf(session, pdfId);
        if (pdf == null) {
            return ResponseEntity.notFound().build();
        }
        Map<String, Object> response = new HashMap<>();
        response.put("pdfId", pdfId);
        response.put("status", pdf.getStatus());
        response.put("fileType", pdf.getFileType());
        return ResponseEntity.ok(response);
    }

    // 결과 화면의 페이지 이미지 (업로드한 PDF 를 그대로 렌더링)
    @GetMapping(value = "/ocr/page-image", produces = MediaType.IMAGE_PNG_VALUE)
    @ResponseBody
    public ResponseEntity<byte[]> pageImage(HttpSession session,
                                            @RequestParam("pdfId") int pdfId,
                                            @RequestParam("page") int page) {
        UnveilPdfVO pdf = findOwnPdf(session, pdfId);
        if (pdf == null) {
            return ResponseEntity.notFound().build();
        }
        try (PDDocument document = PDDocument.load(new File(pdf.getFilePath()))) {
            if (page < 1 || page > document.getNumberOfPages()) {
                return ResponseEntity.notFound().build();
            }
            BufferedImage image = new PDFRenderer(document).renderImageWithDPI(page - 1, 110);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(out.toByteArray());
        } catch (IOException e) {
            logger.error("페이지 이미지 생성 실패 : pdfId={}, page={}", pdfId, page, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /** 로그인한 사용자가 올린 PDF 만 돌려준다. 아니면 null */
    private UnveilPdfVO findOwnPdf(HttpSession session, int pdfId) {
        Integer userSeq = (Integer) session.getAttribute("userSeq");
        return userSeq == null ? null : unveilPdfService.findPdfFile(pdfId, userSeq);
    }
}