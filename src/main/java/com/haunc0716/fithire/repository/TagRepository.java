package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.Tag;
import com.haunc0716.fithire.enums.CultureType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<Tag, UUID> {

    Optional<Tag> findByCode(String code);

    List<Tag> findByCultureTypeAndActiveTrue(CultureType cultureType);
}
