package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.Feature;
import com.haunc0716.fithire.enums.FeatureCode;
import com.haunc0716.fithire.enums.FeatureStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeatureRepository extends JpaRepository<Feature, Long> {

    Optional<Feature> findByCode(FeatureCode code);

    List<Feature> findByStatusAndCodeIn(FeatureStatus status, Collection<FeatureCode> codes);

    List<Feature> findByStatusOrderByNameAsc(FeatureStatus status);
}

