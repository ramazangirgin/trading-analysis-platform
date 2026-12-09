package tr.girgin.backend.trading.analysis.platform.domain.sample.adapter.persistence.entity;

import jakarta.persistence.PostLoad;
import java.time.Instant;
import java.util.Objects;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;

public class SampleEntity {

    private String name;

    private String title;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    private boolean loaded;

    public SampleEntity() {}

    public SampleEntity(String name) {
        this.name = name;
    }

    public SampleEntity(SampleEntity other) {
        this.name = other.name.trim();
    }

    @PostLoad
    void markLoaded() {
        this.loaded = true;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof SampleEntity entity && Objects.equals(name, entity.name);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(name);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title.trim();
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public boolean isLoaded() {
        return loaded;
    }

    public void copyOnto(SampleEntity target) {
        target.name = name;
    }
}
