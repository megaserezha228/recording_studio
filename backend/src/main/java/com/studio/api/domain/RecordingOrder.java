package com.studio.api.domain;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;
import static com.studio.api.domain.StudioTypes.*;

@Entity
@Table(name = "recording_orders")
public class RecordingOrder {
    @Id
    public UUID uuid;
    public String code;
    public String title;
    public String description;
    @Enumerated(EnumType.STRING)
    public Status status;
    @Enumerated(EnumType.STRING)
    public Type type;
    @Enumerated(EnumType.STRING)
    public Priority priority;
    public int clientId;
    public LocalDate recordingDate;
    public int hours;
    public int price;
    public boolean paid;
    public boolean archived;
    @Version
    public Long version;
    public LocalDateTime createdAt;
    public LocalDateTime updatedAt;

    @ElementCollection
    @CollectionTable(name = "order_tags", joinColumns = @JoinColumn(name = "order_uuid"))
    @Column(name = "tag")
    public Set<String> tags = new TreeSet<>();

    public Load workload() {
        if (hours <= 3)
            return Load.SHORT;
        if (hours <= 8)
            return Load.STANDARD;
        return Load.LONG;
    }
}
