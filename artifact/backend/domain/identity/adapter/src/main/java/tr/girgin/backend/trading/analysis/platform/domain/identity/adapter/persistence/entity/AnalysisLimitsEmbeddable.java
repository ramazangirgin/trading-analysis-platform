package tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class AnalysisLimitsEmbeddable implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "ANALYSIS_LIMIT_DAY")
    private Integer day;

    @Column(name = "ANALYSIS_LIMIT_WEEK")
    private Integer week;

    @Column(name = "ANALYSIS_LIMIT_MONTH")
    private Integer month;

    public AnalysisLimitsEmbeddable() {}

    public Integer getDay() {
        return day;
    }

    public void setDay(Integer day) {
        this.day = day;
    }

    public Integer getWeek() {
        return week;
    }

    public void setWeek(Integer week) {
        this.week = week;
    }

    public Integer getMonth() {
        return month;
    }

    public void setMonth(Integer month) {
        this.month = month;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AnalysisLimitsEmbeddable that
                && Objects.equals(day, that.day)
                && Objects.equals(week, that.week)
                && Objects.equals(month, that.month);
    }

    @Override
    public int hashCode() {
        return Objects.hash(day, week, month);
    }
}
