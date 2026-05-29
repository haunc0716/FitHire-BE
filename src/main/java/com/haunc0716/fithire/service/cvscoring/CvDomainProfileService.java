package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.enums.CvDomain;
import com.haunc0716.fithire.service.cvscoring.model.CvDomainProfile;

import java.util.List;

public interface CvDomainProfileService {

    CvDomainProfile getProfile(
            CvDomain domain
    );

    List<CvDomainProfile> getAllProfiles();
}
