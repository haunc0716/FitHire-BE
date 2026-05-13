package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.Cv;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CvRepository extends JpaRepository<Cv, Long> {

    List<Cv> findAllByUserIdOrderByCreatedAtDesc(Long userId);
}
