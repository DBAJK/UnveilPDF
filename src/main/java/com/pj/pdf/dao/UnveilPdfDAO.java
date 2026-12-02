package com.pj.pdf.dao;

import com.pj.pdf.vo.UnveilPdfVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UnveilPdfDAO {
    int idCheck(String userId) throws Exception;

    void saveJoinForm(UnveilPdfVO vo) throws Exception;

    UnveilPdfVO findLoginUser(String userId);

    int updatePassword(@Param("userId") String userId, @Param("userPwd") String userPwd);

    UnveilPdfVO findUserById(String userId);

    void updateUser(UnveilPdfVO vo) throws Exception;

    void savePjForm(UnveilPdfVO vo) throws Exception;

    List<UnveilPdfVO> getUserList();

    List<UnveilPdfVO> getProjectList(UnveilPdfVO vo);
    List<UnveilPdfVO> getProjectById(int projectId);

    void insertPdfFile(UnveilPdfVO vo) throws Exception;
    void insertOcrResult(UnveilPdfVO vo);

    int updatePdfStatus(@Param("pdfId") int pdfId, @Param("status") String status, @Param("fileType") String fileType);

    UnveilPdfVO findPdfFile(@Param("pdfId") int pdfId, @Param("userSeq") int userSeq);

    List<UnveilPdfVO> getPdfResultData(int pdfId) ;
}
