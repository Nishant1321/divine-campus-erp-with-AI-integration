package com.erp.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {


    private String geminiApiKey = "";

    private String geminiModel = "gemini-2.0-flash";

    private String geminiBaseUrl = "https://generativelanguage.googleapis.com/v1beta";

    private String studentServiceUrl = "http://localhost:8082";

    private String courseServiceUrl = "http://localhost:8083";

    private int maxOutputTokens = 1024;

    public String getGeminiApiKey() {
        return geminiApiKey;
    }

    public void setGeminiApiKey(String geminiApiKey) {
        this.geminiApiKey = geminiApiKey;
    }

    public String getGeminiModel() {
        return geminiModel;
    }

    public void setGeminiModel(String geminiModel) {
        this.geminiModel = geminiModel;
    }

    public String getGeminiBaseUrl() {
        return geminiBaseUrl;
    }

    public void setGeminiBaseUrl(String geminiBaseUrl) {
        this.geminiBaseUrl = geminiBaseUrl;
    }

    public String getStudentServiceUrl() {
        return studentServiceUrl;
    }

    public void setStudentServiceUrl(String studentServiceUrl) {
        this.studentServiceUrl = studentServiceUrl;
    }

    public String getCourseServiceUrl() {
        return courseServiceUrl;
    }

    public void setCourseServiceUrl(String courseServiceUrl) {
        this.courseServiceUrl = courseServiceUrl;
    }

    public int getMaxOutputTokens() {
        return maxOutputTokens;
    }

    public void setMaxOutputTokens(int maxOutputTokens) {
        this.maxOutputTokens = maxOutputTokens;
    }

    public boolean isConfigured() {
        return geminiApiKey != null && !geminiApiKey.isBlank();
    }
}
