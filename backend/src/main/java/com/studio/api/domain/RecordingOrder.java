package com.studio.api.domain;

import com.studio.api.dto.OrderData.Input;
import jakarta.persistence.*;
import org.hibernate.annotations.Formula;

import java.time.*;
import java.util.*;

@Entity
@Table(name="recording_orders")
public class RecordingOrder {
    public static final String PRICE_BAND = "case when price >= 20000 then 'HIGH' when price >= 10000 then 'MEDIUM' else 'LOW' end";

    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Integer id;
    @Column(nullable=false, updatable=false)
    private UUID uuid = UUID.randomUUID();
    private String code;
    private String title;
    private String description;
    @ManyToOne(fetch=FetchType.LAZY, optional=false)
    @JoinColumn(name="client_id")
    private Client client;
    @Enumerated(EnumType.STRING)
    private OrderStatus status;
    @Enumerated(EnumType.STRING)
    private RecordingType type;
    @Enumerated(EnumType.STRING)
    private Priority priority;
    private LocalDate recordingDate;
    private int hours;
    private int price;
    private boolean depositPaid;
    private boolean archived;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = createdAt;
    @Version
    private Long version;
    @ElementCollection
    @CollectionTable(name="order_tag", joinColumns=@JoinColumn(name="order_id"))
    @Column(name="tag")
    private Set<String> tags = new HashSet<>();
    @Formula(PRICE_BAND)
    private String priceBand;

    public RecordingOrder() {}

    public void edit(Input input, Client client, Set<String> tags) {
        code = input.code();
        title = input.title();
        description = input.description();
        this.client = client;
        status = input.status();
        type = input.type();
        priority = input.priority();
        recordingDate = input.recordingDate();
        hours = input.hours();
        price = type.price(priority, hours);
        depositPaid = input.depositPaid();
        this.tags.clear();
        this.tags.addAll(tags);
        touch();
    }

    public void archive(boolean value) {
        archived = value;
        touch();
    }

    public void status(OrderStatus value) {
        status = value;
        touch();
    }

    public void tag(String value, boolean add) {
        boolean changed = add ? tags.add(value) : tags.remove(value);
        if (changed) touch();
    }

    private void touch() { updatedAt = LocalDateTime.now(); }

    public UUID uuid() { return uuid; }
    public String code() { return code; }
    public String title() { return title; }
    public String description() { return description; }
    public Client client() { return client; }
    public OrderStatus status() { return status; }
    public RecordingType type() { return type; }
    public Priority priority() { return priority; }
    public LocalDate recordingDate() { return recordingDate; }
    public int hours() { return hours; }
    public int price() { return price; }
    public boolean depositPaid() { return depositPaid; }
    public boolean archived() { return archived; }
    public LocalDateTime createdAt() { return createdAt; }
    public LocalDateTime updatedAt() { return updatedAt; }
    public Long version() { return version; }
    public Set<String> tags() { return Collections.unmodifiableSet(tags); }
    public String priceBand() { return price >= 20000 ? "HIGH" : price >= 10000 ? "MEDIUM" : "LOW"; }
}
