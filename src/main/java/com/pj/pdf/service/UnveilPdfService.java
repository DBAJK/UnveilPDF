package com.pj.pdf.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pj.pdf.dao.UnveilPdfDAO;
import com.pj.pdf.vo.UnveilPdfVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class UnveilPdfService {
    private final ObjectMapper objectMapper = new ObjectMapper(); // ObjectMapper 인스턴스 생성
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Autowired(required = false)
    private UnveilPdfDAO unveilPdfDAO;


    public void saveJoinForm(UnveilPdfVO vo) throws Exception{
        vo.setUserPwd(passwordEncoder.encode(vo.getUserPwd()));
        unveilPdfDAO.saveJoinForm(vo);
    }

    public int idCheck(String userId) throws Exception{
        return unveilPdfDAO.idCheck(userId);
    }

    /**
     * 로그인. 아이디로 조회한 뒤 BCrypt 로 비밀번호를 확인한다. 실패하면 null.
     * 리팩토링 이전에 가입한 평문 비밀번호 계정은 로그인에 성공하는 순간 해시로 바꿔 저장한다.
     */
    public UnveilPdfVO login(String userId, String rawPassword) {
        if (userId == null || rawPassword == null || rawPassword.isEmpty()) {
            return null;
        }
        UnveilPdfVO user = unveilPdfDAO.findLoginUser(userId);
        if (user == null || user.getUserPwd() == null) {
            return null;
        }
        String stored = user.getUserPwd();
        boolean matched;
        if (stored.startsWith("$2a$") || stored.startsWith("$2b$") || stored.startsWith("$2y$")) {
            matched = passwordEncoder.matches(rawPassword, stored);
        } else {
            matched = stored.equals(rawPassword);
            if (matched) {
                unveilPdfDAO.updatePassword(userId, passwordEncoder.encode(rawPassword));
            }
        }
        user.setUserPwd(null);
        return matched ? user : null;
    }

    public UnveilPdfVO findUserById(String userId){
        return unveilPdfDAO.findUserById(userId);
    }

    public void updateUser(UnveilPdfVO vo) throws Exception{
        if (vo.getUserPwd() != null && !vo.getUserPwd().isEmpty()) {
            vo.setUserPwd(passwordEncoder.encode(vo.getUserPwd()));
        }
        unveilPdfDAO.updateUser(vo);
    }
    public List<UnveilPdfVO> getUserList(){
        return unveilPdfDAO.getUserList();
    }
    public void savePjForm(UnveilPdfVO vo) throws Exception{
        unveilPdfDAO.savePjForm(vo);
    }
    public List<UnveilPdfVO> getProjectList(UnveilPdfVO vo){
        return unveilPdfDAO.getProjectList(vo);
    }

    public List<UnveilPdfVO> getProjectById(int projectId){
        return unveilPdfDAO.getProjectById(projectId);
    }

    public void insertPdfFile(UnveilPdfVO vo) throws Exception{
        unveilPdfDAO.insertPdfFile(vo);
    }

    public UnveilPdfVO findPdfFile(int pdfId, int userSeq) {
        return unveilPdfDAO.findPdfFile(pdfId, userSeq);
    }

    public void updatePdfStatus(int pdfId, String status) {
        unveilPdfDAO.updatePdfStatus(pdfId, status, null);
    }

    /** 페이지별 추출 결과 저장 + 완료 처리를 한 트랜잭션으로 (중간 실패 시 일부 페이지만 남지 않게) */
    @Transactional
    public void saveExtractResult(int pdfId, String fileType, List<UnveilPdfVO> pages) {
        for (UnveilPdfVO page : pages) {
            page.setPdfId(pdfId);
            unveilPdfDAO.insertOcrResult(page);
        }
        unveilPdfDAO.updatePdfStatus(pdfId, OcrStatus.DONE, fileType);
    }

    public List<UnveilPdfVO> getPdfResultData(int pdfId){
        return unveilPdfDAO.getPdfResultData(pdfId);
    }
}
