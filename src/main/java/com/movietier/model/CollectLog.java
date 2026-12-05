//20241476-김도훈-(2026-12-05)
package com.movietier.model;

import java.time.LocalDateTime;

/** 수집 기록 한 건(collect_logs) */
public class CollectLog {
    private long id;
    private String jobType;
    private String status;
    private int requestedCount;
    private int insertedCount;
    private int updatedCount;
    private int failedCount;
    private String message;
    private Integer triggeredBy;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;

    private static final java.time.format.DateTimeFormatter TEXT =
        java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** JSP 표시용 시작 시각(JSTL fmt:formatDate는 LocalDateTime을 받지 못한다) */
    public String getStartedAtText() {
        return startedAt == null ? "" : startedAt.format(TEXT);
    }

    /** JSP 표시용 걸린 시간(초). 끝나지 않았으면 null */
    public Long getDurationSeconds() {
        if (startedAt == null || finishedAt == null) {
            return null;
        }
        return java.time.Duration.between(startedAt, finishedAt).getSeconds();
    }

    /** 수집 종류 한국어 이름 */
    public String getJobLabel() {
        if (jobType == null) {
            return "";
        }
        return switch (jobType) {
            case "INITIAL_LIST" -> "초기 목록 수집";
            case "DETAIL" -> "상세 보강";
            case "LATEST" -> "최신 영화 수집";
            case "WELL_KNOWN" -> "유명 영화 보충 수집";
            default -> jobType;
        };
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getJobType() {
        return jobType;
    }

    public void setJobType(String jobType) {
        this.jobType = jobType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getRequestedCount() {
        return requestedCount;
    }

    public void setRequestedCount(int requestedCount) {
        this.requestedCount = requestedCount;
    }

    public int getInsertedCount() {
        return insertedCount;
    }

    public void setInsertedCount(int insertedCount) {
        this.insertedCount = insertedCount;
    }

    public int getUpdatedCount() {
        return updatedCount;
    }

    public void setUpdatedCount(int updatedCount) {
        this.updatedCount = updatedCount;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public void setFailedCount(int failedCount) {
        this.failedCount = failedCount;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Integer getTriggeredBy() {
        return triggeredBy;
    }

    public void setTriggeredBy(Integer triggeredBy) {
        this.triggeredBy = triggeredBy;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }
}
