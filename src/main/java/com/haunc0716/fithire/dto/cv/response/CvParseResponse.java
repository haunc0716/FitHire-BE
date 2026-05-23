package com.haunc0716.fithire.dto.cv.response;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CvParseResponse {
    private String fullName;
    private String email;
    private String phone;
    private String address;
    private String summary;
    private String targetObject;
    private String linkedinUrl;
    private String githubUrl;
    private String portfolioUrl;
    private List<String> skills = new ArrayList<>();
    private List<String> languages = new ArrayList<>();
    private List<EducationItem> educations = new ArrayList<>();
    private List<ExperienceItem> experiences = new ArrayList<>();
    private List<ProjectItem> projects = new ArrayList<>();
    private List<String> certifications = new ArrayList<>();
    private List<String> achievements = new ArrayList<>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EducationItem {
        private String school;
        private String major;
        private String degree;
        private String startDate;
        private String endDate;
        private String gpa;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExperienceItem {
        private String company;
        private String position;
        private String startDate;
        private String endDate;
        private String description;
        private List<String> technologies = new ArrayList<>();
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProjectItem {
        private String name;
        private String role;
        private String description;
        private List<String> technologies = new ArrayList<>();
    }
}
