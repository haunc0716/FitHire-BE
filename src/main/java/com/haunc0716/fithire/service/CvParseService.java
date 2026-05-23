package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.cv.request.CvParseRequest;
import com.haunc0716.fithire.dto.cv.response.CvDetailResponse;
import com.haunc0716.fithire.dto.cv.response.CvParseResponse;
import com.haunc0716.fithire.entity.Cv;
import java.util.List;

public interface CvParseService {

    CvParseResponse parseAndSave(Long userId, CvParseRequest request);

    List<Cv> getMyCvs(Long userId);

    CvDetailResponse getMyCvDetail(Long userId, Long cvId);
}
