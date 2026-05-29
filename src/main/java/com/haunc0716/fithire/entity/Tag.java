package com.haunc0716.fithire.entity;

import com.haunc0716.fithire.enums.CultureType;
import com.haunc0716.fithire.enums.TagType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(
        name = "tags",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_tags_code", columnNames = "code")
        }
)
public class Tag extends BaseEntity {

    @Column(nullable = false, length = 100)
    private String code;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TagType type;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CultureType cultureType;

    @Column(nullable = false)
    private Boolean active = true;
}
